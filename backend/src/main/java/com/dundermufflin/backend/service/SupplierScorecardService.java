package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.SupplierScorecardDtos.Scorecard;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
public class SupplierScorecardService {
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    private final SupplierProductRepository offerings;
    private final PurchaseOrderRepository orders;
    public SupplierScorecardService(SupplierRepository suppliers, ProductRepository products,
            SupplierProductRepository offerings, PurchaseOrderRepository orders) {
        this.suppliers=suppliers; this.products=products; this.offerings=offerings; this.orders=orders;
    }
    public List<Scorecard> list(Long productId, String sortBy, String order) {
        if (productId != null && !products.existsById(productId)) throw ApiException.notFound("Product not found: "+productId);
        if (!"asc".equalsIgnoreCase(order) && !"desc".equalsIgnoreCase(order)) throw ApiException.badRequest("order must be asc or desc");
        Function<Scorecard,Double> key=switch(sortBy.toLowerCase(Locale.ROOT)) {
            case "reliability" -> Scorecard::reliabilityScore;
            case "deliverytime" -> Scorecard::averageDeliveryDays;
            default -> throw ApiException.badRequest("sortBy must be reliability or deliveryTime");
        };
        Comparator<Double> valueOrder="asc".equalsIgnoreCase(order)?Comparator.naturalOrder():Comparator.reverseOrder();
        Comparator<Scorecard> comparator=Comparator.comparing(key,Comparator.nullsLast(valueOrder)).thenComparing(Scorecard::supplierId);
        Map<Long,SupplierProduct> offers=productId==null?Map.of():offerings.findByIdProductIdAndActiveTrue(productId).stream()
            .collect(Collectors.toMap(x->x.getId().getSupplierId(),Function.identity()));
        Map<Long,List<PurchaseOrder>> history=(productId==null?orders.findAll():orders.findByProductId(productId)).stream()
            .collect(Collectors.groupingBy(PurchaseOrder::getSupplierId));
        LocalDate today=LocalDate.now(ZoneOffset.UTC);
        List<Scorecard> result=suppliers.findAllByOrderByIdAsc().stream()
            .filter(s->productId==null||offers.containsKey(s.getId()))
            .map(s->calculate(s,productId,offers.get(s.getId()),history.getOrDefault(s.getId(),List.of()),today))
            .sorted(comparator).toList();
        List<Scorecard> ranked=new ArrayList<>();
        for(int i=0;i<result.size();i++) ranked.add(result.get(i).ranked(i+1));
        return List.copyOf(ranked);
    }
    public Scorecard get(Long supplierId, Long productId) {
        if (!suppliers.existsById(supplierId)) throw ApiException.notFound("Supplier not found: "+supplierId);
        return list(productId,"reliability","desc").stream().filter(x->x.supplierId().equals(supplierId)).findFirst()
            .orElseThrow(()->ApiException.notFound("No active offering for that supplier/product"));
    }
    public static Scorecard calculate(Supplier supplier, Long productId, SupplierProduct offer, List<PurchaseOrder> orders, LocalDate today) {
        // Drafts and pre-send cancellations are not supplier commitments. Open orders are
        // counted only once overdue; not-yet-due orders cannot lower supplier performance.
        List<PurchaseOrder> committed=orders.stream().filter(p->p.getStatus()!=PurchaseOrderStatus.DRAFT
            && (p.getStatus()!=PurchaseOrderStatus.CANCELLED||p.getSentAt()!=null)).toList();
        List<PurchaseOrder> eligible=committed.stream().filter(p->p.getStatus()==PurchaseOrderStatus.RECEIVED
            || p.getStatus()==PurchaseOrderStatus.CANCELLED || (p.getExpectedDate()!=null && p.getExpectedDate().isBefore(today))).toList();
        List<PurchaseOrder> completed=eligible.stream().filter(p->p.getStatus()==PurchaseOrderStatus.RECEIVED).toList();
        List<PurchaseOrder> dated=eligible.stream().filter(p->p.getExpectedDate()!=null
            && (p.getStatus()!=PurchaseOrderStatus.RECEIVED || p.getReceivedAt()!=null)).toList();
        long timely=dated.stream().filter(p->p.getStatus()==PurchaseOrderStatus.RECEIVED
            && !p.getReceivedAt().toLocalDate().isAfter(p.getExpectedDate())).count();
        long ordered=eligible.stream().mapToLong(p->p.getQuantity()).sum();
        long received=eligible.stream().mapToLong(p->Math.max(0, Math.min(p.getQuantity(),p.getReceivedQuantity()))).sum();
        Double t=rate(timely,dated.size()), f=rate(received,ordered), c=rate(completed.size(),eligible.size());
        Double reliability=t==null||f==null||c==null?null:round(.5*t+.3*f+.2*c);
        OptionalDouble average=completed.stream().filter(p->p.getSentAt()!=null&&p.getReceivedAt()!=null&&!p.getReceivedAt().isBefore(p.getSentAt()))
            .mapToDouble(p->Duration.between(p.getSentAt(),p.getReceivedAt()).toSeconds()/86400.0).average();
        int lead=offer!=null&&offer.getLeadTimeDays()!=null?offer.getLeadTimeDays():supplier.getLeadTimeDays();
        return new Scorecard(supplier.getId(),supplier.getName(),supplier.getLocationId(),productId,reliability,
            average.isPresent()?round(average.getAsDouble()):null,t,f,c,committed.size(),completed.size(),eligible.size(),lead,
            offer==null?null:offer.getMaxOrderQuantity(),offer==null?null:offer.getUnitCost(),supplier.getStatus().name(),
            reliability==null?"NO_DATA":eligible.size()<3?"LOW_SAMPLE":"MEASURED",null);
    }
    private static Double rate(long numerator,long denominator) { return denominator==0?null:round(100.0*numerator/denominator); }
    private static double round(double value) { return Math.round(value*100.0)/100.0; }
}
