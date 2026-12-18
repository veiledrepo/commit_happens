package com.dundermufflin.backend.monitoring;

import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.monitoring.MonitoringDtos.*;
import com.dundermufflin.backend.repository.*;
import com.dundermufflin.backend.service.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class InventoryMonitoringService {
    private static final Set<PurchaseOrderStatus> OPEN = EnumSet.of(PurchaseOrderStatus.DRAFT,PurchaseOrderStatus.SENT,
        PurchaseOrderStatus.SHIPPED,PurchaseOrderStatus.PARTIALLY_RECEIVED);
    private final MonitoringStore store;
    private final AnalyticsService analytics;
    private final ProductRepository products;
    private final PurchaseOrderRepository orders;
    private final PurchaseOrderService purchaseOrders;
    private final SupplierRecommendationService suppliers;
    public InventoryMonitoringService(MonitoringStore store,AnalyticsService analytics,ProductRepository products,
                                      PurchaseOrderRepository orders,PurchaseOrderService purchaseOrders,SupplierRecommendationService suppliers) {
        this.store=store; this.analytics=analytics; this.products=products; this.orders=orders; this.purchaseOrders=purchaseOrders; this.suppliers=suppliers;
    }

    @Transactional
    public Run scan(String trigger,Instant start) {
        requireLock();
        var snapshot=analytics.dashboard();
        Instant now=snapshot.generatedAt();
        Set<Long> active=products.findAll().stream().filter(p->Boolean.TRUE.equals(p.getActive())).map(Product::getId).collect(Collectors.toSet());
        Set<Long> openOrders=orders.findByStatusIn(OPEN).stream().map(PurchaseOrder::getProductId).collect(Collectors.toSet());
        Set<String> seen=new HashSet<>();
        // Persist all operational alerts, not just inventory risks. Ignore inactive product rows.
        for(var alert:snapshot.alerts()) {
            if ("PRODUCT".equals(alert.entityType())&&!active.contains(alert.entityId())) continue;
            store.upsertAlert(alert,now);
            seen.add(alert.id());
        }
        for(var alert:store.openAlerts()) if(!seen.contains(alert.alertKey())) store.resolve(alert.id(),now);
        Set<Long> proposed=new HashSet<>();
        for(var forecast:snapshot.inventory()) {
            if(!active.contains(forecast.productId())||openOrders.contains(forecast.productId())||forecast.recommendation()==null) continue;
            var choice=choose(forecast);
            store.upsertRecommendation(forecast.productId(),forecast.name(),choice.supplierId(),choice.name(),
                forecast.recommendation().quantity(),forecast.stockoutDay(),choice.eta(),forecast.risk().name(),choice.warning(),now);
            proposed.add(forecast.productId());
        }
        for(var pending:store.pending()) if(!proposed.contains(pending.productId())) store.supersede(pending.id(),now);
        return store.record(trigger,start,"SUCCESS",active.size(),store.countAlerts(),store.countPending(),null);
    }

    private record Choice(Long supplierId,String name,Integer eta,String warning) {}
    private Choice choose(InventoryForecast f) {
        var mode=f.risk()==Risk.CRITICAL?SupplierRecommendationService.Mode.URGENT:SupplierRecommendationService.Mode.BALANCED;
        var result=suppliers.recommendForForecast(f.productId(),mode,f.recommendation().quantity(),f.stockoutDay());
        return result.candidates().stream().filter(c->Objects.equals(c.supplier().supplierId(),result.recommendedSupplierId()))
            .findFirst().map(c->new Choice(c.supplier().supplierId(),c.supplier().supplierName(),c.estimatedDeliveryDays(),
                c.warnings().isEmpty()?null:String.join(", ",c.warnings())))
            .orElse(new Choice(null,null,null,result.warning()));
    }
    private void requireLock() {if(!store.lock()) throw ApiException.conflict("Monitoring is already running; retry shortly");}

    @Transactional
    public Recommendation approve(long id,Long supplierId,Integer quantity) {
        requireLock();
        var rec=store.recommendation(id).orElseThrow(()->ApiException.notFound("Recommendation not found"));
        if("APPROVED".equals(rec.status())) {
            if(!Objects.equals(supplierId,rec.supplierId())||!Objects.equals(quantity,rec.quantity()))
                throw ApiException.conflict("Recommendation was already approved with different values");
            return rec;
        }
        if(!"PENDING".equals(rec.status())) throw ApiException.conflict("Recommendation is no longer pending");
        if(supplierId==null||quantity==null||!Objects.equals(supplierId,rec.supplierId())||!Objects.equals(quantity,rec.quantity()))
            throw ApiException.conflict("Supplier or quantity changed; refresh recommendations");
        var product=products.findLockedById(rec.productId()).orElseThrow(()->ApiException.conflict("Product is unavailable"));
        if(!Boolean.TRUE.equals(product.getActive())) throw ApiException.conflict("Product is inactive");
        if(!orders.findByProductIdAndStatusIn(rec.productId(),OPEN).isEmpty()) throw ApiException.conflict("Product already has an open purchase order");
        var f=analytics.inventory(rec.productId());
        if(f.recommendation()==null||f.recommendation().quantity()!=quantity)
            throw ApiException.conflict("Forecast changed; run monitoring again");
        var choice=choose(f);
        if(!Objects.equals(choice.supplierId(),supplierId)) throw ApiException.conflict("Supplier eligibility changed; run monitoring again");
        var po=purchaseOrders.create(new PurchaseOrderService.Command("MON-"+UUID.randomUUID(),supplierId,rec.productId(),quantity,0,
            LocalDate.now(ZoneOffset.UTC).plusDays(choice.eta()),PurchaseOrderStatus.DRAFT,
            f.risk()==Risk.CRITICAL?OrderPriority.URGENT:OrderPriority.HIGH,null,"Approved monitoring recommendation "+id,null));
        return store.approve(id,po.getId(),Instant.now());
    }
}
