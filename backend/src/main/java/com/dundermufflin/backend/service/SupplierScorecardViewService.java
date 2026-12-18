package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.SupplierScorecardDtos.Scorecard;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.service.SupplierRecommendationService.Mode;
import com.dundermufflin.backend.service.SupplierRecommendationService.Candidate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.time.Instant;
import java.util.*;
import java.util.function.Function;

@Service
@Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
public class SupplierScorecardViewService {
    public enum Sort { RELIABILITY, DELIVERY_TIME, RELIABILITY_AND_TIME }
    public enum Direction { ASC, DESC }
    public record Row(Long supplierId, String name, int leadTimeDays, Double averageDeliveryDays,
                      Double onTimeRate, Double fillRate, Double completionRate, long ordersConsidered,
                      Double reliabilityScore, Double combinedScore, String confidence, int rank,
                      boolean recommended, List<String> warnings) {
        Row withRank(int newRank) {
            return new Row(supplierId,name,leadTimeDays,averageDeliveryDays,onTimeRate,fillRate,completionRate,
                ordersConsidered,reliabilityScore,combinedScore,confidence,newRank,recommended,warnings);
        }
    }
    public record View(Sort sortedBy, Direction order, Long productId, Integer needByDays, Integer requiredQuantity,
                       Instant generatedAt, Mode mode, Map<String,Double> weights, Map<String,Double> combinedWeights,
                       Long recommendedSupplierId, String warning, List<Row> suppliers) {}
    private final SupplierScorecardService scores;
    private final SupplierRecommendationService recommendations;
    public SupplierScorecardViewService(SupplierScorecardService scores, SupplierRecommendationService recommendations) {
        this.scores=scores; this.recommendations=recommendations;
    }
    public View view(Long productId, String sortBy, String order, Integer needByDays, Integer requiredQuantity) {
        Sort sort; Direction direction;
        try { sort=Sort.valueOf(sortBy.toUpperCase(Locale.ROOT)); direction=Direction.valueOf(order.toUpperCase(Locale.ROOT)); }
        catch(IllegalArgumentException e) { throw ApiException.badRequest("Unsupported scorecard sortBy or order"); }
        if(productId!=null&&productId<=0) throw ApiException.badRequest("productId must be positive");
        if(needByDays!=null&&needByDays<0) throw ApiException.badRequest("needByDays must be non-negative");
        if(requiredQuantity!=null&&requiredQuantity<=0) throw ApiException.badRequest("requiredQuantity must be positive");
        if(productId==null&&(needByDays!=null||requiredQuantity!=null)) throw ApiException.badRequest("Select a product for quantity or deadline");
        Mode mode=needByDays==null?Mode.BALANCED:Mode.URGENT;
        List<Row> rows=new ArrayList<>();
        Long recommended=null; String warning=null;
        Integer deadline=needByDays, quantity=requiredQuantity;
        if(productId!=null) {
            var result=recommendations.recommend(productId,mode.name(),requiredQuantity,needByDays);
            recommended=result.recommendedSupplierId(); warning=result.warning();
            deadline=result.deadlineDays(); quantity=result.requiredQuantity();
            for(Candidate candidate:result.candidates()) rows.add(row(candidate.supplier(),candidate.estimatedDeliveryDays(),
                candidate.priorityScore(),Objects.equals(recommended,candidate.supplier().supplierId()),candidate.warnings()));
        } else {
            for(Scorecard score:scores.list(null,"reliability","desc")) if("ACTIVE".equals(score.status())) {
                List<String> warnings=new ArrayList<>();
                if(score.reliabilityScore()==null) warnings.add("NO_RELIABILITY_HISTORY");
                if(score.averageDeliveryDays()==null) warnings.add("CONFIGURED_ETA_ONLY");
                if("LOW_SAMPLE".equals(score.confidence())) warnings.add("LOW_SAMPLE");
                rows.add(row(score,SupplierRecommendationService.estimatedDays(score),SupplierRecommendationService.priority(score,mode),false,List.copyOf(warnings)));
            }
        }
        Function<Row,Double> key=switch(sort) {
            case RELIABILITY -> Row::reliabilityScore;
            case DELIVERY_TIME -> r->(double)r.leadTimeDays();
            case RELIABILITY_AND_TIME -> Row::combinedScore;
        };
        Comparator<Double> values=direction==Direction.ASC?Comparator.naturalOrder():Comparator.reverseOrder();
        rows.sort(Comparator.comparing(key,Comparator.nullsLast(values)).thenComparing(Row::supplierId));
        List<Row> ranked=new ArrayList<>();
        for(int i=0;i<rows.size();i++) ranked.add(rows.get(i).withRank(i+1));
        double speed=SupplierRecommendationService.speedWeight(mode);
        return new View(sort,direction,productId,deadline,quantity,Instant.now(),mode,Map.of("onTime",.5,"fillRate",.3,"completion",.2),
            Map.of("reliability",1-speed,"speed",speed),recommended,warning,List.copyOf(ranked));
    }
    private static Row row(Scorecard s,int days,Double combined,boolean recommended,List<String> warnings) {
        return new Row(s.supplierId(),s.supplierName(),days,s.averageDeliveryDays(),s.onTimeDeliveryRate(),
            s.fulfilmentRate(),s.completionRate(),s.measuredOrders(),s.reliabilityScore(),combined,s.confidence(),0,recommended,warnings);
    }
}
