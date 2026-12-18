package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.InventoryRepository;
import com.dundermufflin.backend.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ProductManagementService {
    private final ProductRepository products;
    private final InventoryRepository inventory;
    private final CatalogService catalog;
    private final StockService stock;

    public ProductManagementService(ProductRepository products, InventoryRepository inventory,
                                    CatalogService catalog, StockService stock) {
        this.products=products; this.inventory=inventory; this.catalog=catalog; this.stock=stock;
    }

    public record Command(String sku, String name, String unit, String category, String description,
                          BigDecimal price, BigDecimal unitWeightKg, Integer available, Integer reorderLevel,
                          Integer safetyStock, String location, Boolean active) {}
    public record ProductStock(Product product, Inventory inventory, long incoming) {}

    public List<ProductStock> list() {
        Map<Long, Inventory> quantities=inventory.findAll().stream().collect(Collectors.toMap(Inventory::getProductId, i -> i));
        Map<Long, Long> incoming=stock.incomingByProduct();
        return products.findAll().stream().sorted(Comparator.comparing(Product::getId))
                .map(p -> new ProductStock(p, quantities.getOrDefault(p.getId(), CatalogService.emptyInventory(p.getId())),
                        incoming.getOrDefault(p.getId(), 0L))).toList();
    }

    public ProductStock get(Long id) {
        Product p = catalog.requireProduct(id);
        return new ProductStock(p, inventory.findById(id).orElseGet(() -> CatalogService.emptyInventory(id)), stock.incomingByProduct().getOrDefault(id,0L));
    }

    @Transactional
    public ProductStock create(Command r) {
        Product p = new Product();
        applyProduct(p,r,true);
        p=products.saveAndFlush(p);
        applyInventory(p.getId(),r,true);
        return get(p.getId());
    }

    @Transactional
    public ProductStock update(Long id, Command r) {
        Product p=catalog.lockProduct(id);
        applyProduct(p,r,false);
        products.saveAndFlush(p);
        applyInventory(id,r,false);
        return get(id);
    }

    @Transactional
    public void delete(Long id) { catalog.deleteProduct(id); }

    private void applyProduct(Product p, Command r, boolean create) {
        if (create || r.sku()!=null) {
            String sku=ServiceChecks.required(r.sku(),"SKU",60).toUpperCase(Locale.ROOT);
            boolean duplicate=create ? products.findBySkuIgnoreCase(sku).isPresent()
                    : products.existsBySkuIgnoreCaseAndIdNot(sku,p.getId());
            if (duplicate) throw ApiException.conflict("SKU already exists");
            p.setSku(sku);
        }
        if (create || r.name()!=null) p.setName(ServiceChecks.required(r.name(),"Product name",150));
        if (r.unit()!=null) p.setUnit(ServiceChecks.optional(r.unit(),"Unit",30));
        if (r.category()!=null) p.setCategory(ServiceChecks.optional(r.category(),"Category",100));
        if (r.description()!=null) p.setDescription(ServiceChecks.optional(r.description(),"Description",2000));
        if (r.price()!=null) p.setUnitPrice(ServiceChecks.decimal(r.price(),"Price",14,2,false));
        if (r.unitWeightKg()!=null) p.setUnitWeightKg(ServiceChecks.decimal(r.unitWeightKg(),"Weight",12,3,false));
        if (r.active()!=null) p.setActive(r.active());
    }

    private void applyInventory(Long id, Command r, boolean create) {
        Inventory row=stock.lockOrCreate(id);
        if (r.available()!=null) {
            int target=ServiceChecks.nonNegative(r.available(),"Available stock");
            int delta=target-row.getAvailableQuantity();
            // Generic full-row product edits may contain a stale available quantity.
            // Only initial stock is accepted here; later changes use the explicit ledger API.
            if (delta!=0 && !create) throw ApiException.conflict("Stock changed or was edited; use a stock adjustment");
            if (delta!=0) stock.adjustStock(id,delta,"Initial product stock");
        }
        if (r.reorderLevel()!=null) row.setReorderLevel(ServiceChecks.nonNegative(r.reorderLevel(),"Reorder level"));
        if (r.safetyStock()!=null) row.setSafetyStock(ServiceChecks.nonNegative(r.safetyStock(),"Safety stock"));
        if (r.location()!=null) row.setStorageLocation(ServiceChecks.optional(r.location(),"Storage location",100));
        row.setUpdatedAt(UtcTime.now());
        inventory.saveAndFlush(row);
    }
}
