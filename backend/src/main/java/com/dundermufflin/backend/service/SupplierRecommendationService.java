package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.SupplierScorecardDtos.Scorecard;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.LocationRepository;
import com.dundermufflin.backend.entity.Location;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.util.*;

@Service
@Transactional(readOnly=true, isolation=Isolation.REPEATABLE_READ)
public class SupplierRecommendationService {
    public enum Mode { RELIABLE, BALANCED, URGENT }
    public record Candidate(Scorecard supplier, int estimatedDeliveryDays, Double priorityScore,
                            boolean eligible, List<String> warnings) {}
    public record Recommendations(Long productId, Mode mode, Integer requiredQuantity, Integer deadlineDays,
                                  Long recommendedSupplierId, String warning, List<Candidate> candidates) {}
    private final SupplierScorecardService scores;
    private final AnalyticsService analytics;
    private final LocationRepository locations;
    public SupplierRecommendationService(SupplierScorecardService scores, AnalyticsService analytics, LocationRepository locations) {
        this.scores=scores; this.analytics=analytics; this.locations=locations;
    }
    public Recommendations recommend(Long productId, String mode, Integer quantity, Integer deadline) {
        if(productId==null||productId<=0) throw ApiException.badRequest("positive productId required");
        if(quantity!=null&&quantity<=0) throw ApiException.badRequest("requiredQuantity must be positive");
        if(deadline!=null&&deadline<0) throw ApiException.badRequest("deadlineDays must be non-negative");
        Mode selected;
        try { selected=Mode.valueOf(mode.toUpperCase(Locale.ROOT)); }
        catch(IllegalArgumentException e) { throw ApiException.badRequest("mode must be RELIABLE, BALANCED or URGENT"); }
        var forecast=analytics.inventory(productId);
        Integer effectiveQuantity=quantity!=null?quantity:forecast.recommendation()==null?null:forecast.recommendation().quantity();
        Integer effectiveDeadline=deadline!=null?deadline:forecast.stockoutDay();
        return recommendForForecast(productId,selected,effectiveQuantity,effectiveDeadline);
    }
    // Monitoring already has a forecast snapshot. Avoid recalculating the full inventory for every product.
    public Recommendations recommendForForecast(Long productId, Mode selected, Integer effectiveQuantity, Integer effectiveDeadline) {
        var pickupIds=locations.findByTypeIgnoreCaseOrderByIdAsc("SUPPLIER").stream().map(Location::getId).collect(Collectors.toSet());
        return rank(productId,selected,effectiveQuantity,effectiveDeadline,scores.list(productId,"reliability","desc"),pickupIds);
    }
    static int estimatedDays(Scorecard s) {
        return Math.max(s.configuredLeadTimeDays(),s.averageDeliveryDays()==null?0:(int)Math.ceil(s.averageDeliveryDays()));
    }
    static double speedWeight(Mode mode) {
        return switch(mode) {case RELIABLE->.2;case BALANCED->.5;case URGENT->.7;};
    }
    static Double priority(Scorecard s, Mode mode) {
        double weight=speedWeight(mode);
        return s.reliabilityScore()==null?null:Math.round(100.0*((1-weight)*s.reliabilityScore()+weight*100.0/(1+estimatedDays(s))))/100.0;
    }
    static Recommendations rank(Long productId, Mode mode, Integer quantity, Integer deadline, List<Scorecard> scores, Set<Long> pickupIds) {
        List<Candidate> candidates=new ArrayList<>();
        for (Scorecard s:scores) {
            if (!"ACTIVE".equals(s.status())) continue;
            int delivery=estimatedDays(s);
            Double combined=priority(s,mode);
            List<String> reasons=new ArrayList<>();
            if(s.sourceLocationId()==null||!pickupIds.contains(s.sourceLocationId())) reasons.add("NO_PICKUP_LOCATION");
            if(s.reliabilityScore()==null) reasons.add("NO_RELIABILITY_HISTORY");
            if(deadline!=null&&delivery>deadline) reasons.add("DEADLINE_MISSED");
            if(quantity!=null&&(s.maxOrderQuantity()==null||s.maxOrderQuantity()<quantity))
                reasons.add(s.maxOrderQuantity()==null?"CAPACITY_UNKNOWN":"CAPACITY_TOO_LOW");
            boolean eligible=reasons.isEmpty();
            if("LOW_SAMPLE".equals(s.confidence())) reasons.add("LOW_SAMPLE");
            if(s.averageDeliveryDays()==null) reasons.add("CONFIGURED_ETA_ONLY");
            candidates.add(new Candidate(s,delivery,combined,eligible,List.copyOf(reasons)));
        }
        candidates.sort(Comparator.comparing(Candidate::eligible).reversed()
            .thenComparing(Candidate::priorityScore,Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparingInt(Candidate::estimatedDeliveryDays).thenComparing(x->x.supplier().supplierId()));
        Long recommended=candidates.stream().filter(Candidate::eligible).map(x->x.supplier().supplierId()).findFirst().orElse(null);
        return new Recommendations(productId,mode,quantity,deadline,recommended,
            recommended==null?"No supplier meets known requirements; review deadline, quantity and missing history/capacity.":null,List.copyOf(candidates));
    }
}
