package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ShipmentService {
    private final ShipmentRepository shipments;
    private final ShipmentTrackingRepository tracking;
    private final LocationRepository locations;
    private final ProductRepository products;
    private final CatalogService catalog;
    private final StockService stock;
    private final CustomerOrderRepository orders;
    private final PurchaseOrderRepository purchaseOrders;
    private final SupplierProductRepository supplierProducts;
    private final ShipmentStatusHistoryRepository statusHistory;
    private final FleetService fleet;
    private final boolean demoCompatibility;
    private final String defaultWarehouse;
    private final String defaultSupplier;
    private final String demoProductSku;
    private final int demoQuantity;
    public ShipmentService(ShipmentRepository shipments, ShipmentTrackingRepository tracking,
        LocationRepository locations, ProductRepository products, CatalogService catalog, StockService stock,
        CustomerOrderRepository orders, PurchaseOrderRepository purchaseOrders,
        ShipmentStatusHistoryRepository statusHistory, FleetService fleet, SupplierProductRepository supplierProducts,
        @Value("${app.demo.compatibility:false}") boolean demoCompatibility,
        @Value("${app.warehouse.name:Bengaluru Warehouse}") String defaultWarehouse,
        @Value("${app.supplier.name:Demo Paper Supplier}") String defaultSupplier,
        @Value("${app.demo.product-sku:PAP-A4-001}") String demoProductSku,
        @Value("${app.demo.quantity:1}") int demoQuantity) {
        this.shipments=shipments; this.tracking=tracking; this.locations=locations; this.products=products;
        this.catalog=catalog; this.stock=stock; this.demoCompatibility=demoCompatibility;
        this.orders=orders; this.purchaseOrders=purchaseOrders; this.statusHistory=statusHistory; this.fleet=fleet; this.supplierProducts=supplierProducts;
        this.defaultWarehouse=defaultWarehouse; this.defaultSupplier=defaultSupplier;
        this.demoProductSku=demoProductSku; this.demoQuantity=demoQuantity;
    }

    @Transactional(readOnly = true)
    public List<ShipmentResponse> list() {
        List<Shipment> all = shipments.findAllByOrderByIdDesc();
        if (all.isEmpty()) return List.of();
        Map<Long,Location> locs = locations.findAll().stream().collect(Collectors.toMap(Location::getId, l -> l));
        Map<Long,Product> prods = products.findAll().stream().collect(Collectors.toMap(Product::getId, p -> p));
        Map<Long,List<ShipmentTracking>> histories = tracking.findByShipmentIdInOrderByRecordedAtAscIdAsc(all.stream().map(Shipment::getId).toList())
            .stream().collect(Collectors.groupingBy(ShipmentTracking::getShipmentId));
        LocalDateTime now=UtcTime.now();
        return all.stream().map(s -> dto(s, locs.get(s.getSourceId()), locs.get(s.getDestinationId()),
            prods.get(s.getProductId()), histories.getOrDefault(s.getId(), List.of()), now)).toList();
    }

    @Transactional(readOnly = true)
    public ShipmentResponse get(Long id) { return dto(require(id)); }
    @Transactional(readOnly = true)
    public ShipmentResponse getByTracking(String number) {
        return dto(shipments.findByTrackingNumber(number).orElseThrow(() -> ApiException.notFound("Tracking number not found")));
    }

    @Transactional
    public ShipmentResponse create(CreateShipmentRequest request) {
        Long src=request.sourceId(), dest=request.destinationId(), product=request.productId();
        Integer qty=request.quantity();
        boolean isDemo=false;
        // Explicit opt-in compatibility for the currently incomplete NewShipmentForm.
        if (demoCompatibility && (src==null || dest==null || product==null || qty==null)) {
            if (src==null) {
                if (request.origin()!=null && !request.origin().equalsIgnoreCase("HQ"))
                    src=namedLocation(request.origin()).getId();
                else src=namedLocation(defaultWarehouse).getId();
            }
            if (dest==null) {
                if (request.destination()==null || request.destination().isBlank()) throw ApiException.badRequest("Destination is required");
                dest=demoDestination(request.destination()).getId();
            }
            if (product==null) product=products.findBySkuIgnoreCase(demoProductSku)
                .orElseThrow(() -> ApiException.badRequest("Configure an existing APP_DEMO_PRODUCT_SKU")).getId();
            if (qty==null) qty=demoQuantity;
            isDemo=true;
        }
        if (src==null || dest==null || product==null || qty==null)
            throw ApiException.badRequest("sourceId, destinationId, productId and quantity are required");
        ShipmentType type=request.shipmentType()==null ? ShipmentType.OUTBOUND : request.shipmentType();
        return createInternal(src, dest, product, qty, type, UtcTime.local(request.expectedDeliveryAt()), isDemo, null, null);
    }

    @Transactional
    public ShipmentResponse restock(RestockRequest request) {
        catalog.requireProduct(request.productId());
        Long source=request.sourceId()==null ? namedLocation(defaultSupplier).getId() : request.sourceId();
        Long destination=request.destinationId()==null ? namedLocation(defaultWarehouse).getId() : request.destinationId();
        if (!"SUPPLIER".equalsIgnoreCase(catalog.requireLocation(source).getType()))
            throw ApiException.badRequest("Restock source must be a SUPPLIER");
        if (!"WAREHOUSE".equalsIgnoreCase(catalog.requireLocation(destination).getType()))
            throw ApiException.badRequest("Restock destination must be a WAREHOUSE");
        int lead=stock.leadTime(request.productId());
        int days=request.expedite() ? Math.max(1, (int)Math.ceil(lead/2.0)) : lead;
        return createInternal(source,destination,request.productId(),request.quantity(),ShipmentType.INBOUND,UtcTime.now().plusDays(days),false, null, null);
    }

    // These package-level helpers are called by the locked order/PO service transaction.
    ShipmentResponse createForOrder(CustomerOrder order, Customer customer) {
        if (customer.getLocationId() == null)
            throw ApiException.conflict("Set the customer's delivery location before dispatch");
        if (!shipments.findByOrderIdOrderByIdAsc(order.getId()).isEmpty())
            throw ApiException.conflict("Order already has a shipment");
        return createInternal(warehouse().getId(), customer.getLocationId(), order.getProductId(),
                order.getQuantity(), ShipmentType.OUTBOUND, order.getExpectedDeliveryAt(), false, order.getId(), null);
    }

    ShipmentResponse createForPurchase(PurchaseOrder po, Supplier supplier) {
        if (supplier.getLocationId() == null)
            throw ApiException.conflict("Set the supplier's pickup location before shipping");
        if (!shipments.findByPurchaseOrderIdOrderByIdAsc(po.getId()).isEmpty())
            throw ApiException.conflict("Purchase order already has a shipment");
        Location source = catalog.requireLocation(supplier.getLocationId());
        if (!"SUPPLIER".equalsIgnoreCase(source.getType()))
            throw ApiException.conflict("Supplier pickup location must have type SUPPLIER");
        LocalDateTime eta = po.getExpectedDate() == null ? UtcTime.now().plusDays(supplier.getLeadTimeDays())
                : po.getExpectedDate().atTime(23, 59);
        return createInternal(source.getId(), warehouse().getId(), po.getProductId(),
                po.getQuantity() - po.getReceivedQuantity(), ShipmentType.INBOUND, eta, false, null, po.getId());
    }

    private ShipmentResponse createInternal(Long srcId, Long destId, Long productId, int qty,
            ShipmentType type, LocalDateTime eta, boolean demo, Long orderId, Long purchaseOrderId) {
        if (srcId.equals(destId)) throw ApiException.badRequest("Source and destination must differ");
        if (qty<=0) throw ApiException.badRequest("Quantity must be positive");
        Location src=catalog.requireLocation(srcId);
        Location dest=catalog.requireLocation(destId);
        if (!Boolean.TRUE.equals(src.getActive()) || !Boolean.TRUE.equals(dest.getActive()))
            throw ApiException.conflict("Shipment locations must be active");
        Product product = catalog.lockProduct(productId);
        if (!Boolean.TRUE.equals(product.getActive())) throw ApiException.conflict("Product is inactive");
        LocalDateTime now=UtcTime.now();
        if (orderId == null && purchaseOrderId == null && eta!=null && eta.isBefore(now.minusSeconds(5)))
            throw ApiException.badRequest("Expected delivery cannot be in the past");
        if (type==ShipmentType.INBOUND && eta==null) eta=now.plusDays(stock.leadTime(productId));
        Shipment s=new Shipment();
        s.setTrackingNumber((demo?"DEMO-":"DM-")+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(Locale.ROOT));
        s.setSourceId(srcId); s.setDestinationId(destId); s.setProductId(productId);
        s.setQuantity(qty); s.setShipmentType(type); s.setStatus(ShipmentStatus.IN_TRANSIT);
        s.setCurrentLatitude(src.getLatitude()); s.setCurrentLongitude(src.getLongitude());
        s.setCreatedAt(now); s.setUpdatedAt(now); s.setExpectedDeliveryAt(eta);
        s.setDispatchedAt(now); s.setSimulated(demo); s.setOrderId(orderId); s.setPurchaseOrderId(purchaseOrderId);
        shipments.saveAndFlush(s);
        if (type == ShipmentType.OUTBOUND)
            stock.dispatch(productId, qty, orderId != null, StockReference.shipment(s, "Shipment dispatched"));
        record(s,now,"REGISTERED_ORIGIN");
        recordStatus(s,null,ShipmentStatus.IN_TRANSIT.name(),null,now);
        return dto(s);
    }

    @Transactional
    public ShipmentResponse status(Long id, ShipmentStatus next) {
        Shipment s=locked(id);
        if (next == null) throw ApiException.badRequest("Status is required");
        if (s.getStatus()==ShipmentStatus.DELIVERED) {
            if (next!=ShipmentStatus.DELIVERED)
                throw ApiException.conflict("Delivered shipments cannot be reopened");
            // Explicit reconfirmation can repair old deliveries recorded before this fix.
            // Never receive stock twice or change the original deliveredAt.
            Location dest=catalog.requireLocation(s.getDestinationId());
            if (!Objects.equals(s.getCurrentLatitude(),dest.getLatitude()) ||
                !Objects.equals(s.getCurrentLongitude(),dest.getLongitude())) {
                setDestination(s,dest);
                persistEvent(s,UtcTime.now(),"REGISTERED_DESTINATION");
            }
            return dto(s);
        }
        if (s.getStatus()==next) return dto(s);
        LocalDateTime now=UtcTime.now();
        if (next==ShipmentStatus.DELIVERED) {
            completeDelivery(s,catalog.requireLocation(s.getDestinationId()),now);
        } else {
            String previous = s.getStatus().name();
            s.setStatus(next);
            ensureCoordinates(s);
            persistEvent(s,now,"STATUS_EVENT");
            recordStatus(s,previous,next.name(),s.getDelayReason(),now);
        }
        return dto(s);
    }

    // A confirmed delivery is an arrival event at the registered destination,
    // not a new measurement from a GPS device.
    private void completeDelivery(Shipment s, Location dest, LocalDateTime now) {
        if (s.getPurchaseOrderId() != null) {
            PurchaseOrder po = lockPurchase(s.getPurchaseOrderId());
            if (po.getStatus() != PurchaseOrderStatus.SHIPPED && po.getStatus() != PurchaseOrderStatus.PARTIALLY_RECEIVED)
                throw ApiException.conflict("Purchase order cannot be received from " + po.getStatus());
            int remaining = po.getQuantity() - po.getReceivedQuantity();
            if (remaining > 0) stock.receive(po.getProductId(), remaining, StockReference.shipment(s, "Purchase shipment received"));
            po.setReceivedQuantity(po.getQuantity());
            po.setStatus(PurchaseOrderStatus.RECEIVED);
            po.setLastReceivedAt(now); po.setReceivedAt(now);
            purchaseOrders.save(po);
            supplierProducts.recordReceipt(po.getSupplierId(), po.getProductId());
        } else if (s.getShipmentType()==ShipmentType.INBOUND) {
            stock.receive(s.getProductId(), s.getQuantity(), StockReference.shipment(s, "Inbound shipment received"));
        }
        if (s.getOrderId() != null) {
            CustomerOrder order = lockOrder(s.getOrderId());
            if (order.getStatus() != CustomerOrderStatus.DISPATCHED)
                throw ApiException.conflict("Customer order is not dispatched");
            order.setStatus(CustomerOrderStatus.DELIVERED);
            order.setDeliveredAt(now);
            orders.save(order);
        }
        String previous = s.getStatus().name();
        setDestination(s,dest);
        s.setStatus(ShipmentStatus.DELIVERED);
        s.setDeliveredAt(now);
        persistEvent(s,now,"REGISTERED_DESTINATION");
        recordStatus(s,previous,ShipmentStatus.DELIVERED.name(),null,now);
        fleet.release(s);
    }

    private void setDestination(Shipment s, Location dest) {
        s.setCurrentLatitude(dest.getLatitude());
        s.setCurrentLongitude(dest.getLongitude());
    }

    private void persistEvent(Shipment s, LocalDateTime now, String source) {
        s.setUpdatedAt(now);
        shipments.save(s);
        record(s,now,source);
    }

    @Transactional
    public ShipmentResponse updateLocation(Long id, LocationUpdate req) {
        Shipment s=locked(id);
        if (s.getStatus()==ShipmentStatus.DELIVERED) throw ApiException.conflict("Delivered shipment cannot receive new GPS updates");
        double lat=req.latitude(), lng=req.longitude();
        if (!Double.isFinite(lat)||!Double.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180)
            throw ApiException.badRequest("Invalid coordinates");
        BigDecimal speed=ServiceChecks.decimal(req.speedKmh(),"Speed",9,3,false);
        BigDecimal heading=ServiceChecks.decimal(req.heading(),"Heading",6,3,false);
        BigDecimal accuracy=ServiceChecks.decimal(req.accuracyM(),"Accuracy",10,3,false);
        if (heading!=null && heading.compareTo(BigDecimal.valueOf(360))>=0)
            throw ApiException.badRequest("Heading must be less than 360 degrees");
        String note=ServiceChecks.optional(req.note(),"Tracking note",1000);
        LocalDateTime now=UtcTime.now();
        s.setCurrentLatitude(lat); s.setCurrentLongitude(lng); s.setUpdatedAt(now);
        shipments.save(s); record(s,now,"MANUAL_GPS",speed,heading,accuracy,note);
        return dto(s);
    }

    @Transactional(readOnly = true)
    public List<TrackingResponse> history(Long id) {
        require(id);
        return tracking.findByShipmentIdOrderByRecordedAtAscIdAsc(id).stream()
            .map(t -> new TrackingResponse(t.getId(),t.getShipmentId(),t.getLatitude(),t.getLongitude(),t.getStatus(),UtcTime.instant(t.getRecordedAt()),t.getSpeedKmh(),t.getHeading(),t.getAccuracyM(),t.getLocationSource(),t.getNote())).toList();
    }

    @Transactional
    public ShipmentResponse assign(Long id, Long driverId, Long vehicleId) {
        Shipment s = locked(id);
        fleet.assign(s, driverId, vehicleId);
        s.setUpdatedAt(UtcTime.now());
        shipments.save(s);
        return dto(s);
    }

    @Transactional
    public void cancel(Long id) {
        Shipment s=locked(id);
        if (s.getOrderId() != null || s.getPurchaseOrderId() != null)
            throw ApiException.conflict("Cancel linked shipments through the order or purchase order");
        cancelInternal(s);
    }

    void cancelForPurchase(PurchaseOrder po) {
        for (Shipment linked : shipments.findByPurchaseOrderIdOrderByIdAsc(po.getId())) {
            Shipment s = locked(linked.getId());
            cancelInternal(s);
        }
    }

    private void cancelInternal(Shipment s) {
        if (s.getStatus()==ShipmentStatus.DELIVERED) throw ApiException.conflict("Delivered shipment history must be retained");
        if (s.getShipmentType()==ShipmentType.OUTBOUND) stock.returnDirectShipment(s);
        fleet.release(s);
        recordStatus(s,s.getStatus().name(),"CANCELLED","Shipment cancelled",UtcTime.now());
        tracking.deleteByShipmentId(s.getId());
        tracking.flush();
        shipments.delete(s);
        shipments.flush();
    }

    // A deliberately manual, opt-in demo route. Never generates real GPS data.
    @Transactional
    public ShipmentResponse simulateStep(Long id) {
        if (!demoCompatibility) throw ApiException.badRequest("Demo simulation disabled");
        Shipment s=locked(id);
        if (!s.getTrackingNumber().startsWith("DEMO-")) throw ApiException.badRequest("Only DEMO shipments can be simulated");
        if (s.getStatus()==ShipmentStatus.DELIVERED) return dto(s);
        ensureCoordinates(s);
        Location dest=catalog.requireLocation(s.getDestinationId());
        double dLat=dest.getLatitude()-s.getCurrentLatitude(), dLng=dest.getLongitude()-s.getCurrentLongitude();
        double distance=Math.hypot(dLat,dLng);
        double step=s.getStatus()==ShipmentStatus.DELAYED?0.03:0.12;
        LocalDateTime now=UtcTime.now();
        if (distance<=step) {
            // One final DELIVERED event, with exact coordinates, under the same lock.
            completeDelivery(s,dest,now);
        } else {
            double fraction=step/distance;
            s.setCurrentLatitude(s.getCurrentLatitude()+dLat*fraction);
            s.setCurrentLongitude(s.getCurrentLongitude()+dLng*fraction);
            persistEvent(s,now,"SIMULATED");
        }
        return dto(s);
    }

    private Shipment require(Long id) { return shipments.findById(id).orElseThrow(() -> ApiException.notFound("Shipment not found: "+id)); }
    // Acquire linked owner before shipment. Other workflows use the same order.
    private Shipment locked(Long id) {
        ShipmentRepository.ShipmentLinks links = shipments.findLinksById(id)
                .orElseThrow(() -> ApiException.notFound("Shipment not found: "+id));
        if (links.getOrderId() != null) lockOrder(links.getOrderId());
        if (links.getPurchaseOrderId() != null) lockPurchase(links.getPurchaseOrderId());
        return shipments.findLockedById(id).orElseThrow(() -> ApiException.notFound("Shipment not found: "+id));
    }
    private CustomerOrder lockOrder(Long id) {
        return orders.findLockedById(id).orElseThrow(() -> ApiException.notFound("Order not found: "+id));
    }
    private PurchaseOrder lockPurchase(Long id) {
        return purchaseOrders.findLockedById(id).orElseThrow(() -> ApiException.notFound("Purchase order not found: "+id));
    }
    private Location warehouse() {
        Location location = namedLocation(defaultWarehouse);
        if (!"WAREHOUSE".equalsIgnoreCase(location.getType()))
            throw ApiException.conflict("Configure a WAREHOUSE location for dispatch and receipts");
        return location;
    }

    private Location namedLocation(String name) {
        return locations.findFirstByNameIgnoreCaseOrderByIdAsc(name).orElseThrow(() -> ApiException.badRequest("Create location first: "+name));
    }

    private Location demoDestination(String name) {
        Optional<Location> exact=locations.findFirstByNameIgnoreCaseOrderByIdAsc(name);
        if (exact.isPresent()) return exact.get();
        // These are the public demo city-centre coordinates already used by the frontend.
        double[] coordinates=switch(name.trim().toLowerCase(Locale.ROOT)) {
            case "bengaluru" -> new double[]{12.9716,77.5946};
            case "mysuru" -> new double[]{12.2958,76.6394};
            case "chennai" -> new double[]{13.0827,80.2707};
            case "hyderabad" -> new double[]{17.385,78.4867};
            case "hubballi" -> new double[]{15.3647,75.124};
            case "mangaluru" -> new double[]{12.9141,74.856};
            case "pune" -> new double[]{18.5204,73.8567};
            case "kochi" -> new double[]{9.9312,76.2673};
            default -> throw ApiException.badRequest("Unknown demo destination: "+name);
        };
        Location l=new Location(); l.setName(name.trim()); l.setType("CUSTOMER");
        l.setLatitude(coordinates[0]); l.setLongitude(coordinates[1]); return locations.saveAndFlush(l);
    }

    private void ensureCoordinates(Shipment s) {
        if (s.getCurrentLatitude()==null || s.getCurrentLongitude()==null) {
            Location src=catalog.requireLocation(s.getSourceId());
            s.setCurrentLatitude(src.getLatitude()); s.setCurrentLongitude(src.getLongitude());
        }
    }
    private void record(Shipment s, LocalDateTime when, String source) {
        record(s,when,source,null,null,null,null);
    }
    private void record(Shipment s, LocalDateTime when, String source, BigDecimal speed, BigDecimal heading,
                        BigDecimal accuracy, String note) {
        ShipmentTracking t=new ShipmentTracking();
        t.setShipmentId(s.getId()); t.setLatitude(s.getCurrentLatitude()); t.setLongitude(s.getCurrentLongitude());
        t.setRecordedAt(when); t.setStatus(s.getStatus()); t.setLocationSource(source); t.setSpeedKmh(speed); t.setHeading(heading); t.setAccuracyM(accuracy); t.setNote(note); tracking.saveAndFlush(t);
    }
    private void recordStatus(Shipment s, String previous, String next, String reason, LocalDateTime when) {
        ShipmentStatusHistory event = new ShipmentStatusHistory();
        event.setShipmentId(s.getId()); event.setTrackingNumber(s.getTrackingNumber());
        event.setPreviousStatus(previous); event.setNewStatus(next); event.setReason(reason); event.setRecordedAt(when);
        statusHistory.save(event);
    }
    private ShipmentResponse dto(Shipment s) {
        return dto(s,catalog.requireLocation(s.getSourceId()),catalog.requireLocation(s.getDestinationId()),
            catalog.requireProduct(s.getProductId()),tracking.findByShipmentIdOrderByRecordedAtAscIdAsc(s.getId()),UtcTime.now());
    }
    private static ShipmentResponse dto(Shipment s, Location src, Location dest, Product product, List<ShipmentTracking> history, LocalDateTime now) {
        double lat=s.getCurrentLatitude()==null?src.getLatitude():s.getCurrentLatitude();
        double lng=s.getCurrentLongitude()==null?src.getLongitude():s.getCurrentLongitude();
        List<List<Double>> path=history.stream().map(t -> List.of(t.getLatitude(),t.getLongitude())).toList();
        if (path.isEmpty()) path=List.of(List.of(src.getLatitude(),src.getLongitude()),List.of(lat,lng));
        boolean delayed=s.getStatus()==ShipmentStatus.DELAYED || (s.getStatus()!=ShipmentStatus.DELIVERED && s.getExpectedDeliveryAt()!=null && s.getExpectedDeliveryAt().isBefore(now));
        ShipmentStatus displayed=delayed?ShipmentStatus.DELAYED:s.getStatus();
        ShipmentTracking latest=history.isEmpty()?null:history.get(history.size()-1);
        return new ShipmentResponse(s.getId(), s.getTrackingNumber(),src.getName(),dest.getName(),displayed,lat,lng,
            dest.getLatitude(),dest.getLongitude(),UtcTime.instant(s.getUpdatedAt()),path,s.getShipmentType(),
            src.getId(),dest.getId(),product.getId(),product.getName(),s.getQuantity(),UtcTime.instant(s.getCreatedAt()),
            UtcTime.instant(s.getExpectedDeliveryAt()),UtcTime.instant(s.getDeliveredAt()),delayed,dest.getName(),Boolean.TRUE.equals(s.getSimulated()) || s.getTrackingNumber().startsWith("DEMO-"),
            s.getDriverId(),s.getVehicleId(),s.getOrderId(),s.getPurchaseOrderId(),UtcTime.instant(s.getDispatchedAt()),
            latest==null?null:latest.getHeading(),latest==null?null:latest.getSpeedKmh(),s.getPauseReason(),
            s.getNote()!=null?s.getNote():latest==null?null:latest.getNote(),s.getDelayReason());
    }
}
