package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.repository.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SupplierScorecardServiceTest {
    private static final LocalDate TODAY=LocalDate.of(2026,12,18);
    private Supplier supplier(long id) {
        Supplier s=mock(Supplier.class);
        when(s.getId()).thenReturn(id); when(s.getName()).thenReturn("Supplier "+id);
        when(s.getStatus()).thenReturn(SupplierStatus.ACTIVE); when(s.getLeadTimeDays()).thenReturn(5);
        return s;
    }
    private PurchaseOrder po(long supplier, PurchaseOrderStatus status, int qty,int received, long deadline, Long completion) {
        PurchaseOrder p=new PurchaseOrder(); p.setSupplierId(supplier); p.setProductId(1L); p.setStatus(status);
        p.setQuantity(qty); p.setReceivedQuantity(received); p.setSentAt(TODAY.minusDays(10).atStartOfDay());
        p.setExpectedDate(TODAY.plusDays(deadline));
        if(completion!=null)p.setReceivedAt(TODAY.plusDays(completion).atStartOfDay());
        return p;
    }
    @Test void scoreUsesOnlyMatureCommitmentsAndActualReceipts() {
        var score=SupplierScorecardService.calculate(supplier(1),1L,null,List.of(
            po(1,PurchaseOrderStatus.RECEIVED,100,100,-2, -3L),
            po(1,PurchaseOrderStatus.PARTIALLY_RECEIVED,100,50,-1,null),
            po(1,PurchaseOrderStatus.SENT,100,0,2,null),
            po(1,PurchaseOrderStatus.DRAFT,100,0,-1,null)),TODAY);
        assertEquals(50.0,score.onTimeDeliveryRate()); assertEquals(75.0,score.fulfilmentRate());
        assertEquals(50.0,score.completionRate()); assertEquals(57.5,score.reliabilityScore());
        assertEquals(7.0,score.averageDeliveryDays()); assertEquals(2,score.measuredOrders());
        assertEquals("LOW_SAMPLE",score.confidence());
    }
    @Test void noHistoryIsUnknownRatherThanPerfectOrZero() {
        var score=SupplierScorecardService.calculate(supplier(1),null,null,List.of(),TODAY);
        assertNull(score.reliabilityScore()); assertNull(score.averageDeliveryDays()); assertEquals("NO_DATA",score.confidence());
    }
    @Test void filteringAndSortingNullsLastInEitherDirection() {
        var sr=mock(SupplierRepository.class); var pr=mock(ProductRepository.class);
        var offers=mock(SupplierProductRepository.class); var orders=mock(PurchaseOrderRepository.class);
        var supplierRows=List.of(supplier(1),supplier(2),supplier(3),supplier(4));
        when(sr.findAllByOrderByIdAsc()).thenReturn(supplierRows);
        when(pr.existsById(1L)).thenReturn(true);
        when(offers.findByIdProductIdAndActiveTrue(1L)).thenReturn(List.of(new SupplierProduct(1L,1L),new SupplierProduct(2L,1L),new SupplierProduct(3L,1L)));
        PurchaseOrder a=po(1,PurchaseOrderStatus.RECEIVED,10,10,-1,-2L);
        PurchaseOrder b=po(2,PurchaseOrderStatus.RECEIVED,10,10,-2,-1L);
        when(orders.findByProductId(1L)).thenReturn(List.of(a,b));
        var svc=new SupplierScorecardService(sr,pr,offers,orders);
        assertEquals(List.of(1L,2L,3L),svc.list(1L,"reliability","desc").stream().map(x->x.supplierId()).toList());
        assertEquals(List.of(2L,1L,3L),svc.list(1L,"reliability","asc").stream().map(x->x.supplierId()).toList());
        assertEquals(List.of(1L,2L,3L),svc.list(1L,"deliveryTime","asc").stream().map(x->x.supplierId()).toList());
    }
}
