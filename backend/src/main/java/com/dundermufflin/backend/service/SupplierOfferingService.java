package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.SupplierScorecardDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class SupplierOfferingService {
    private final SupplierProductRepository offerings;
    private final SupplierRepository suppliers;
    private final ProductRepository products;
    public SupplierOfferingService(SupplierProductRepository offerings, SupplierRepository suppliers, ProductRepository products) {
        this.offerings=offerings; this.suppliers=suppliers; this.products=products;
    }
    public List<Offering> list(Long supplierId) {
        if (!suppliers.existsById(supplierId)) throw ApiException.notFound("Supplier not found: "+supplierId);
        return offerings.findByIdSupplierId(supplierId).stream().sorted(Comparator.comparing(x->x.getId().getProductId())).map(SupplierOfferingService::dto).toList();
    }
    @Transactional
    public Offering upsert(Long supplierId, Long productId, OfferingRequest request) {
        // Serialize updates to offerings for this supplier, including initial inserts.
        suppliers.findLockedById(supplierId).orElseThrow(()->ApiException.notFound("Supplier not found: "+supplierId));
        if (!products.existsById(productId)) throw ApiException.notFound("Product not found: "+productId);
        SupplierProduct entry=offerings.findById(new SupplierProductId(supplierId,productId)).orElseGet(()->new SupplierProduct(supplierId,productId));
        // PUT replaces the optional offer values; null represents unknown.
        entry.setUnitCost(request.unitCost());
        entry.setLeadTimeDays(request.leadTimeDays());
        entry.setMaxOrderQuantity(request.maxOrderQuantity());
        entry.setActive(request.active()==null || request.active());
        return dto(offerings.saveAndFlush(entry));
    }
    private static Offering dto(SupplierProduct o) {
        return new Offering(o.getId().getSupplierId(),o.getId().getProductId(),o.getUnitCost(),o.getLeadTimeDays(),o.getMaxOrderQuantity(),o.isActive());
    }
}
