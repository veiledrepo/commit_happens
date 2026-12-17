package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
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
    private final boolean demoCompatibility;
    private final String defaultWarehouse;
    private final String defaultSupplier;
    private final String demoProductSku;
    private final int demoQuantity;
    public ShipmentService(ShipmentRepository shipments, ShipmentTrackingRepository tracking,
        LocationRepository locations, ProductRepository products, CatalogService catalog, StockService stock,
        @Value("${APP_DEMO_COMPATIBILITY:false}") boolean demoCompatibility,
        @Value("${APP_WAREHOUSE_NAME:Bengaluru Warehouse}") String defaultWarehouse,
        @Value("${APP_SUPPLIER_NAME:Demo Paper Supplier}") String defaultSupplier,
        @Value("${APP_DEMO_PRODUCT_SKU:PAP-A4-001}") String demoProductSku,
        @Value("${APP_DEMO_QUANTITY:1}") int demoQuantity) {
        this.shipments=shipments; this.tracking=tracking; this.locations=locations; this.products=products;
        this.catalog=catalog; this.stock=stock; this.demoCompatibility=demoCompatibility;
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
        return createInternal(src, dest, product, qty, type, UtcTime.local(request.expectedDeliveryAt()), isDemo);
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
        return createInternal(source,destination,request.productId(),request.quantity(),ShipmentType.INBOUND,UtcTime.now().plusDays(days),false);
    }

    private ShipmentResponse createInternal(Long srcId, Long destId, Long productId, int qty, ShipmentType type, LocalDateTime eta, boolean demo) {
        if (srcId.equals(destId)) throw ApiException.badRequest("Source and destination must differ");
        if (qty<=0) throw ApiException.badRequest("Quantity must be positive");
        Location src=catalog.requireLocation(srcId);
        catalog.requireLocation(destId);
        catalog.lockProduct(productId);
        LocalDateTime now=UtcTime.now();
        if (eta!=null && eta.isBefore(now.minusSeconds(5))) throw ApiException.badRequest("Expected delivery cannot be in the past");
        if (type==ShipmentType.INBOUND && eta==null) eta=now.plusDays(stock.leadTime(productId));
        if (type==ShipmentType.OUTBOUND) stock.adjust(productId,-qty);
        Shipment s=new Shipment();
        s.setTrackingNumber((demo?"DEMO-":"DM-")+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(Locale.ROOT));
        s.setSourceId(srcId); s.setDestinationId(destId); s.setProductId(productId);
        s.setQuantity(qty); s.setShipmentType(type); s.setStatus(ShipmentStatus.IN_TRANSIT);
        s.setCurrentLatitude(src.getLatitude()); s.setCurrentLongitude(src.getLongitude());
        s.setCreatedAt(now); s.setUpdatedAt(now); s.setExpectedDeliveryAt(eta);
        shipments.saveAndFlush(s);
        record(s,now);
        return dto(s);
    }

    @Transactional
    public ShipmentResponse status(Long id, ShipmentStatus next) {
        Shipment s=locked(id);
        if (s.getStatus()==ShipmentStatus.DELIVERED) {
            if (next!=ShipmentStatus.DELIVERED)
                throw ApiException.conflict("Delivered shipments cannot be reopened");
            // Explicit reconfirmation can repair old deliveries recorded before this fix.
            // Never receive stock twice or change the original deliveredAt.
            Location dest=catalog.requireLocation(s.getDestinationId());
            if (!Objects.equals(s.getCurrentLatitude(),dest.getLatitude()) ||
                !Objects.equals(s.getCurrentLongitude(),dest.getLongitude())) {
                setDestination(s,dest);
                persistEvent(s,UtcTime.now());
            }
            return dto(s);
        }
        if (s.getStatus()==next) return dto(s);
        LocalDateTime now=UtcTime.now();
        if (next==ShipmentStatus.DELIVERED) {
            completeDelivery(s,catalog.requireLocation(s.getDestinationId()),now);
        } else {
            s.setStatus(next);
            ensureCoordinates(s);
            persistEvent(s,now);
        }
        return dto(s);
    }

    // A confirmed delivery is an arrival event at the registered destination,
    // not a new measurement from a GPS device.
    private void completeDelivery(Shipment s, Location dest, LocalDateTime now) {
        if (s.getShipmentType()==ShipmentType.INBOUND) stock.adjust(s.getProductId(),s.getQuantity());
        setDestination(s,dest);
        s.setStatus(ShipmentStatus.DELIVERED);
        s.setDeliveredAt(now);
        persistEvent(s,now);
    }

    private void setDestination(Shipment s, Location dest) {
        s.setCurrentLatitude(dest.getLatitude());
        s.setCurrentLongitude(dest.getLongitude());
    }

    private void persistEvent(Shipment s, LocalDateTime now) {
        s.setUpdatedAt(now);
        shipments.save(s);
        record(s,now);
    }

    @Transactional
    public ShipmentResponse updateLocation(Long id, LocationUpdate req) {
        Shipment s=locked(id);
        if (s.getStatus()==ShipmentStatus.DELIVERED) throw ApiException.conflict("Delivered shipment cannot receive new GPS updates");
        double lat=req.latitude(), lng=req.longitude();
        if (!Double.isFinite(lat)||!Double.isFinite(lng)||Math.abs(lat)>90||Math.abs(lng)>180)
            throw ApiException.badRequest("Invalid coordinates");
        LocalDateTime now=UtcTime.now();
        s.setCurrentLatitude(lat); s.setCurrentLongitude(lng); s.setUpdatedAt(now);
        shipments.save(s); record(s,now);
        return dto(s);
    }

    @Transactional(readOnly = true)
    public List<TrackingResponse> history(Long id) {
        require(id);
        return tracking.findByShipmentIdOrderByRecordedAtAscIdAsc(id).stream()
            .map(t -> new TrackingResponse(t.getId(),t.getShipmentId(),t.getLatitude(),t.getLongitude(),t.getStatus(),UtcTime.instant(t.getRecordedAt()))).toList();
    }

    @Transactional
    public void cancel(Long id) {
        Shipment s=locked(id);
        if (s.getStatus()==ShipmentStatus.DELIVERED) throw ApiException.conflict("Delivered shipment history must be retained");
        if (s.getShipmentType()==ShipmentType.OUTBOUND) stock.adjust(s.getProductId(),s.getQuantity());
        tracking.deleteByShipmentId(id);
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
            persistEvent(s,now);
        }
        return dto(s);
    }

    private Shipment require(Long id) { return shipments.findById(id).orElseThrow(() -> ApiException.notFound("Shipment not found: "+id)); }
    private Shipment locked(Long id) { return shipments.findLockedById(id).orElseThrow(() -> ApiException.notFound("Shipment not found: "+id)); }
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
    private void record(Shipment s, LocalDateTime when) {
        ShipmentTracking t=new ShipmentTracking();
        t.setShipmentId(s.getId()); t.setLatitude(s.getCurrentLatitude()); t.setLongitude(s.getCurrentLongitude());
        t.setRecordedAt(when); t.setStatus(s.getStatus()); tracking.saveAndFlush(t);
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
        return new ShipmentResponse(s.getId(), s.getTrackingNumber(),src.getName(),dest.getName(),displayed,lat,lng,
            dest.getLatitude(),dest.getLongitude(),UtcTime.instant(s.getUpdatedAt()),path,s.getShipmentType(),
            src.getId(),dest.getId(),product.getId(),product.getName(),s.getQuantity(),UtcTime.instant(s.getCreatedAt()),
            UtcTime.instant(s.getExpectedDeliveryAt()),UtcTime.instant(s.getDeliveredAt()),delayed,dest.getName(),s.getTrackingNumber().startsWith("DEMO-"));
    }
}
