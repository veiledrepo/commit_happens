package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StockService {
    private final InventoryRepository inventory;
    private final ProductRepository products;
    private final ShipmentRepository shipments;
    private final CatalogService catalog;

    public StockService(InventoryRepository inventory, ProductRepository products, ShipmentRepository shipments, CatalogService catalog) {
        this.inventory = inventory; this.products = products; this.shipments = shipments; this.catalog = catalog;
    }

    @Transactional(readOnly = true)
    public List<InventoryResponse> list() {
        Map<Long,Inventory> rows = inventory.findAll().stream().collect(Collectors.toMap(Inventory::getProductId, x -> x));
        Map<Long,List<Shipment>> inbound = openInbound().stream().collect(Collectors.groupingBy(Shipment::getProductId));
        LocalDateTime now = UtcTime.now();
        return products.findAll().stream().sorted(Comparator.comparing(Product::getId))
            .map(p -> dto(p, rows.getOrDefault(p.getId(), CatalogService.emptyInventory(p.getId())), inbound.getOrDefault(p.getId(), List.of()), now)).toList();
    }

    @Transactional(readOnly = true)
    public InventoryResponse get(Long id) {
        Product p = catalog.requireProduct(id);
        return dto(p, inventory.findById(id).orElseGet(() -> CatalogService.emptyInventory(id)),
            openInbound().stream().filter(s -> s.getProductId().equals(id)).toList(), UtcTime.now());
    }

    @Transactional
    public InventoryResponse upsert(Long productId, InventoryRequest request) {
        catalog.lockProduct(productId);
        if (!Double.isFinite(request.dailyUse())) throw ApiException.badRequest("Daily usage must be finite");
        Inventory row = inventory.findById(productId).orElseGet(() -> CatalogService.emptyInventory(productId));
        row.setOnHand(request.onHand()); row.setDailyUse(request.dailyUse()); row.setLeadTimeDays(request.leadTimeDays());
        row.setUpdatedAt(UtcTime.now());
        inventory.saveAndFlush(row);
        return get(productId);
    }

    // Lock the owning product even if the inventory row does not exist.
    // Calling code must already be in a write transaction.
    Inventory lockOrCreate(Long productId) {
        catalog.lockProduct(productId);
        return inventory.findById(productId).orElseGet(() -> inventory.saveAndFlush(CatalogService.emptyInventory(productId)));
    }

    void adjust(Long productId, int delta) {
        Inventory row = lockOrCreate(productId);
        long next = (long) row.getOnHand() + delta;
        if (next < 0) throw ApiException.conflict("Insufficient stock for product " + productId);
        if (next > Integer.MAX_VALUE) throw ApiException.conflict("Inventory quantity exceeds supported range");
        row.setOnHand((int)next); row.setUpdatedAt(UtcTime.now());
        inventory.save(row);
    }

    private List<Shipment> openInbound() {
        return shipments.findByShipmentTypeAndStatusNot(ShipmentType.INBOUND, ShipmentStatus.DELIVERED);
    }

    int leadTime(Long productId) {
        return inventory.findById(productId).map(Inventory::getLeadTimeDays).orElse(5);
    }

    private static InventoryResponse dto(Product p, Inventory i, List<Shipment> inbound, LocalDateTime now) {
        // Only shipments with a known ETA can be projected; creation requires ETA for inbound.
        List<InboundResponse> arrivals = inbound.stream().filter(s -> s.getExpectedDeliveryAt() != null)
            .sorted(Comparator.comparing(Shipment::getExpectedDeliveryAt))
            .map(s -> new InboundResponse(s.getId(), s.getQuantity(), UtcTime.etaDays(s.getExpectedDeliveryAt(), now),
               UtcTime.instant(s.getExpectedDeliveryAt()))).toList();
        return new InventoryResponse(p.getId(), p.getSku(), p.getName(), p.getUnit() == null ? "units" : p.getUnit(),
            i.getOnHand(), i.getDailyUse(), i.getLeadTimeDays(), arrivals, UtcTime.instant(i.getUpdatedAt()));
    }
}
