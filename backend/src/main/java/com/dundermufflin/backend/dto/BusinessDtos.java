package com.dundermufflin.backend.dto;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.service.*;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.Locale;

/** DTO adapters deliberately keep database enum spelling and entity internals out of frontend JSON. */
public final class BusinessDtos {
    private BusinessDtos() {}

    public static <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null) return null; // partial update
        try {
            return Enum.valueOf(type, value.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_"));
        } catch (IllegalArgumentException e) {
            throw ApiException.badRequest("Invalid " + type.getSimpleName() + ": " + value);
        }
    }

    public static String display(Enum<?> value) {
        if (value == null) return null;
        String lower = value.name().toLowerCase(Locale.ROOT).replace('_',' ');
        return Character.toUpperCase(lower.charAt(0)) + lower.substring(1);
    }

    private static Instant instant(LocalDateTime dateTime) {
        return dateTime == null ? null : dateTime.toInstant(ZoneOffset.UTC);
    }

    // Nullable fields permit both a complete edit form and status-only PUT.
    // Echoed IDs, calculated amounts and timestamps are accepted but never mapped into commands.
    // Required-on-create validation is enforced by the service.
    public record CustomerRequest(Long id,@Size(max=150) String name, @Size(max=150) String contact,
                                  @Email @Size(max=254) String email, @Size(max=40) String phone,
                                  @Size(max=100) String city, @Size(max=2000) String address,
                                  @Size(max=20) String postalCode, @Positive Long locationId,
                                  String status, @Size(max=2000) String notes) {
        public PartnerService.CustomerCommand command() {
            return new PartnerService.CustomerCommand(name,contact,email,phone,city,address,postalCode,
                    locationId,parse(CustomerStatus.class,status),notes);
        }
    }
    public record CustomerResponse(Long id,String name,String contact,String email,String phone,String city,
                                   String address,String postalCode,Long locationId,String status,String notes) {
        public static CustomerResponse from(Customer c) {
            return new CustomerResponse(c.getId(),c.getName(),c.getContact(),c.getEmail(),c.getPhone(),c.getCity(),
                    c.getAddress(),c.getPostalCode(),c.getLocationId(),display(c.getStatus()),c.getNotes());
        }
    }

    public record SupplierRequest(Long id,Double onTimeRate,@Size(max=150) String name,@Size(max=150) String contact,
                                  @Email @Size(max=254) String email,@Size(max=40) String phone,
                                  @Size(max=100) String city,@Size(max=2000) String address,
                                  @Size(max=20) String postalCode,@Positive Long locationId,
                                  @PositiveOrZero Integer leadTimeDays,String status,@Size(max=2000) String notes) {
        public PartnerService.SupplierCommand command() {
            return new PartnerService.SupplierCommand(name,contact,email,phone,city,address,postalCode,locationId,
                    leadTimeDays,parse(SupplierStatus.class,status),notes);
        }
    }
    public record SupplierResponse(Long id,String name,String contact,String email,String phone,String city,
                                   String address,String postalCode,Long locationId,Integer leadTimeDays,
                                   Double onTimeRate,String status,String notes) {
        public static SupplierResponse from(Supplier s,Double onTimeRate) {
            return new SupplierResponse(s.getId(),s.getName(),s.getContact(),s.getEmail(),s.getPhone(),s.getCity(),
                    s.getAddress(),s.getPostalCode(),s.getLocationId(),s.getLeadTimeDays(),onTimeRate,
                    display(s.getStatus()),s.getNotes());
        }
    }

    public record ProductWriteRequest(Long id,Integer onHand,Integer reserved,Long incoming,@Size(max=60) String sku,@Size(max=150) String name,@Size(max=30) String unit,
                                      @Size(max=100) String category,@Size(max=2000) String description,
                                      @PositiveOrZero @Digits(integer=12,fraction=2) BigDecimal price,
                                      @PositiveOrZero @Digits(integer=9,fraction=3) BigDecimal unitWeightKg,
                                      @PositiveOrZero Integer available,@PositiveOrZero Integer reorderLevel,
                                      @PositiveOrZero Integer safetyStock,@Size(max=100) String location,Boolean active) {
        public ProductManagementService.Command command() {
            return new ProductManagementService.Command(sku,name,unit,category,description,price,unitWeightKg,
                    available,reorderLevel,safetyStock,location,active);
        }
    }
    public record ProductStockResponse(Long id,String sku,String name,String unit,String category,String description,
                                       BigDecimal price,BigDecimal unitWeightKg,Integer onHand,Integer available,
                                       Integer reserved,long incoming,Integer reorderLevel,Integer safetyStock,
                                       String location,Boolean active) {
        public static ProductStockResponse from(ProductManagementService.ProductStock stock) {
            Product p=stock.product(); Inventory i=stock.inventory();
            return new ProductStockResponse(p.getId(),p.getSku(),p.getName(),p.getUnit()==null?"units":p.getUnit(),
                    p.getCategory(),p.getDescription(),p.getUnitPrice(),p.getUnitWeightKg(),i.getOnHand(),
                    i.getAvailableQuantity(),i.getReservedQuantity(),stock.incoming(),i.getReorderLevel(),
                    i.getSafetyStock(),i.getStorageLocation(),p.getActive());
        }
    }

    public record OrderRequest(Long id,String currencyCode,Instant confirmedAt,Instant dispatchedAt,Instant deliveredAt,Instant cancelledAt,@Size(max=60) String number,@Positive Long customerId,@Positive Long productId,
                               @Positive Integer quantity,LocalDate date,String status,String priority,
                               @PositiveOrZero @Digits(integer=12,fraction=2) BigDecimal unitPrice,
                               Instant expectedDeliveryAt,@Size(max=2000) String notes,@Size(max=1000) String cancellationReason) {
        public OrderService.Command command() {
            return new OrderService.Command(number,customerId,productId,quantity,date,
                    parse(CustomerOrderStatus.class,status),parse(OrderPriority.class,priority),unitPrice,
                    expectedDeliveryAt==null?null:LocalDateTime.ofInstant(expectedDeliveryAt,ZoneOffset.UTC),
                    notes,cancellationReason);
        }
    }
    public record OrderResponse(Long id,String number,Long customerId,Long productId,Integer quantity,LocalDate date,
                                String status,String priority,BigDecimal unitPrice,String currencyCode,
                                Instant expectedDeliveryAt,Instant confirmedAt,Instant dispatchedAt,Instant deliveredAt,
                                Instant cancelledAt,String notes,String cancellationReason) {
        public static OrderResponse from(CustomerOrder o) {
            return new OrderResponse(o.getId(),o.getOrderNumber(),o.getCustomerId(),o.getProductId(),o.getQuantity(),
                    o.getOrderDate(),display(o.getStatus()),display(o.getPriority()),o.getUnitPrice(),o.getCurrencyCode(),
                    instant(o.getExpectedDeliveryAt()),instant(o.getConfirmedAt()),instant(o.getDispatchedAt()),
                    instant(o.getDeliveredAt()),instant(o.getCancelledAt()),o.getNotes(),o.getCancellationReason());
        }
    }

    public record PurchaseRequest(Long id,LocalDate date,String currencyCode,Instant sentAt,Instant shippedAt,Instant lastReceivedAt,Instant receivedAt,Instant cancelledAt,@Size(max=60) String number,@Positive Long supplierId,@Positive Long productId,
                                  @Positive Integer quantity,@PositiveOrZero Integer received,LocalDate expected,
                                  String status,String priority,@PositiveOrZero @Digits(integer=12,fraction=2) BigDecimal unitCost,
                                  @Size(max=2000) String notes,@Size(max=1000) String cancellationReason) {
        public PurchaseOrderService.Command command() {
            return new PurchaseOrderService.Command(number,supplierId,productId,quantity,received,expected,
                    parse(PurchaseOrderStatus.class,status),parse(OrderPriority.class,priority),unitCost,notes,cancellationReason);
        }
    }
    public record PurchaseResponse(Long id,String number,Long supplierId,Long productId,Integer quantity,Integer received,
                                   LocalDate expected,LocalDate date,String status,String priority,BigDecimal unitCost,
                                   String currencyCode,Instant sentAt,Instant shippedAt,Instant lastReceivedAt,
                                   Instant receivedAt,Instant cancelledAt,String notes,String cancellationReason) {
        public static PurchaseResponse from(PurchaseOrder p) {
            return new PurchaseResponse(p.getId(),p.getOrderNumber(),p.getSupplierId(),p.getProductId(),p.getQuantity(),
                    p.getReceivedQuantity(),p.getExpectedDate(),p.getOrderDate(),display(p.getStatus()),display(p.getPriority()),
                    p.getUnitCost(),p.getCurrencyCode(),instant(p.getSentAt()),instant(p.getShippedAt()),
                    instant(p.getLastReceivedAt()),instant(p.getReceivedAt()),instant(p.getCancelledAt()),p.getNotes(),
                    p.getCancellationReason());
        }
    }
    public record BusinessStatusRequest(@NotBlank String status) {}
    public record ReceiptRequest(@NotNull @PositiveOrZero Integer received) {}

    public record DriverRequest(Long id,@Size(max=150) String name,@Size(max=40) String phone,@Size(max=80) String licence,
                                LocalDate licenceExpiry,String status,@Size(max=2000) String notes) {
        public FleetService.DriverCommand command() {
            return new FleetService.DriverCommand(name,phone,licence,licenceExpiry,parse(DriverStatus.class,status),notes);
        }
    }
    public record DriverResponse(Long id,String name,String phone,String licence,LocalDate licenceExpiry,String status,String notes) {
        public static DriverResponse from(Driver d) {
            return new DriverResponse(d.getId(),d.getName(),d.getPhone(),d.getLicence(),d.getLicenceExpiry(),display(d.getStatus()),d.getNotes());
        }
    }

    public record VehicleRequest(Long id,@Size(max=60) String reg,String type,
                                 @Positive @Digits(integer=9,fraction=3) BigDecimal capacityKg,LocalDate maintenanceDue,
                                 LocalDate lastMaintenanceDate,String status,@Size(max=2000) String notes) {
        public FleetService.VehicleCommand command() {
            return new FleetService.VehicleCommand(reg,parse(VehicleType.class,type),capacityKg,maintenanceDue,
                    lastMaintenanceDate,parse(VehicleStatus.class,status),notes);
        }
    }
    public record VehicleResponse(Long id,String reg,String type,BigDecimal capacityKg,LocalDate maintenanceDue,
                                  LocalDate lastMaintenanceDate,String status,String notes) {
        public static VehicleResponse from(Vehicle v) {
            return new VehicleResponse(v.getId(),v.getRegistrationNumber(),display(v.getType()),v.getCapacityKg(),
                    v.getMaintenanceDue(),v.getLastMaintenanceDate(),display(v.getStatus()),v.getNotes());
        }
    }

    public record AssignmentRequest(@NotNull @Positive Long driverId,@NotNull @Positive Long vehicleId) {}

    // A client may request only an Adjustment; all other movement types are system-generated.
    public record StockAdjustmentRequest(@NotNull @Positive Long productId,@NotNull Integer quantity,
                                         String type,@NotBlank @Size(max=1000) String reason) {}
    public record StockMovementResponse(Long id,Long productId,String type,Integer quantity,Integer onHandDelta,
                                        Integer reservedDelta,Integer onHandAfter,Integer reservedAfter,Long orderId,
                                        Long purchaseOrderId,Long shipmentId,String referenceNumber,String reason,
                                        Instant createdAt,LocalDate date) {
        public static StockMovementResponse from(StockMovement m) {
            return new StockMovementResponse(m.getId(),m.getProductId(),display(m.getType()),m.getQuantity(),m.getOnHandDelta(),
                    m.getReservedDelta(),m.getOnHandAfter(),m.getReservedAfter(),m.getOrderId(),m.getPurchaseOrderId(),
                    m.getShipmentId(),m.getReferenceNumber(),m.getReason(),instant(m.getCreatedAt()),
                    m.getCreatedAt()==null?null:m.getCreatedAt().toLocalDate());
        }
    }
    public record ShipmentStatusEventResponse(Long id,Long shipmentId,String trackingNumber,String previousStatus,
                                              String newStatus,String reason,Instant recordedAt) {
        public static ShipmentStatusEventResponse from(ShipmentStatusHistory h) {
            return new ShipmentStatusEventResponse(h.getId(),h.getShipmentId(),h.getTrackingNumber(),h.getPreviousStatus(),
                    h.getNewStatus(),h.getReason(),instant(h.getRecordedAt()));
        }
    }
}
