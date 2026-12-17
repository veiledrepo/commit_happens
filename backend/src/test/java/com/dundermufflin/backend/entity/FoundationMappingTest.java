package com.dundermufflin.backend.entity;

import jakarta.persistence.*;
import org.junit.jupiter.api.Test;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FoundationMappingTest {
    @Test
    void initializesDefaultsWithoutDuplicatingAvailableStock() {
        Inventory inventory = new Inventory();
        assertEquals(0, inventory.getAvailableQuantity());
        inventory.setOnHand(500);
        inventory.setReservedQuantity(100);
        assertEquals(400, inventory.getAvailableQuantity());
        assertEquals(0, inventory.getReorderLevel());
        assertEquals(5, inventory.getLeadTimeDays());
        assertNull(inventory.getVersion());

        assertEquals(CustomerStatus.ACTIVE, new Customer().getStatus());
        assertEquals(SupplierStatus.ACTIVE, new Supplier().getStatus());
        assertEquals(5, new Supplier().getLeadTimeDays());
        assertEquals(DriverStatus.AVAILABLE, new Driver().getStatus());
        assertEquals(VehicleStatus.AVAILABLE, new Vehicle().getStatus());
        assertEquals(CustomerOrderStatus.RECEIVED, new CustomerOrder().getStatus());
        assertEquals(OrderPriority.NORMAL, new CustomerOrder().getPriority());
        assertEquals(PurchaseOrderStatus.DRAFT, new PurchaseOrder().getStatus());
        assertEquals(0, new PurchaseOrder().getReceivedQuantity());
        assertEquals("INR", new PurchaseOrder().getCurrencyCode());
        assertTrue(new Product().getActive());
        assertTrue(new Location().getActive());
    }

    @Test
    void timestampsUseUtcAndCreationTimeIsPreserved() {
        Customer customer = new Customer();
        LocalDateTime before = LocalDateTime.now(ZoneOffset.UTC);
        customer.initialiseTimestamps();
        LocalDateTime created = customer.getCreatedAt();
        assertFalse(created.isBefore(before));
        assertEquals(created, customer.getUpdatedAt());
        customer.touchUpdatedAt();
        assertEquals(created, customer.getCreatedAt());
        assertFalse(customer.getUpdatedAt().isBefore(created));
    }

    @Test
    void optimisticVersionsAreNullableBeforePersistence() throws Exception {
        for (Class<?> type : List.of(Product.class, Customer.class, Supplier.class,
                Driver.class, Vehicle.class, CustomerOrder.class, PurchaseOrder.class,
                Inventory.class, Shipment.class)) {
            Field version = findField(type, "version");
            assertNotNull(version.getAnnotation(Version.class), type.getSimpleName());
            assertFalse(version.getAnnotation(Column.class).nullable());
            assertEquals(Long.class, version.getType());
            version.setAccessible(true);
            assertNull(version.get(type.getConstructor().newInstance()));
        }
    }

    @Test
    void legacyTrackingDoesNotInventAssignmentsOrGpsTelemetry() {
        Shipment shipment = new Shipment();
        assertNull(shipment.getDriverId());
        assertNull(shipment.getVehicleId());
        assertNull(shipment.getOrderId());
        assertNull(shipment.getPurchaseOrderId());
        assertNull(shipment.getSimulated());
        ShipmentTracking tracking = new ShipmentTracking();
        assertNull(tracking.getHeading());
        assertNull(tracking.getSpeedKmh());
        assertNull(tracking.getLocationSource());
    }

    @Test
    void financialAndGpsDecimalsHaveCorrectPrecision() throws Exception {
        assertDecimal(Product.class, "unitPrice", 14, 2);
        assertDecimal(CustomerOrder.class, "unitPrice", 14, 2);
        assertDecimal(PurchaseOrder.class, "unitCost", 14, 2);
        assertDecimal(Vehicle.class, "capacityKg", 12, 3);
        assertDecimal(ShipmentTracking.class, "heading", 6, 3);
        assertDecimal(ShipmentTracking.class, "speedKmh", 9, 3);
    }

    @Test
    void auditsSupportCreationButRejectJpaUpdatesAndDeletes() throws Exception {
        StockMovement movement = new StockMovement();
        movement.initialiseTimestamp();
        assertNotNull(movement.getCreatedAt());
        assertThrows(IllegalStateException.class, movement::preventMutation);

        ShipmentStatusHistory history = new ShipmentStatusHistory();
        history.initialiseTimestamp();
        assertNotNull(history.getRecordedAt());
        assertThrows(IllegalStateException.class, history::preventMutation);
        for (Class<?> type : List.of(StockMovement.class, ShipmentStatusHistory.class)) {
            var callback = type.getDeclaredMethod("preventMutation");
            assertNotNull(callback.getAnnotation(PreUpdate.class));
            assertNotNull(callback.getAnnotation(PreRemove.class));
        }
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try { return current.getDeclaredField(name); }
            catch (NoSuchFieldException ignored) { }
        }
        throw new NoSuchFieldException(name);
    }

    private static void assertDecimal(Class<?> type, String name, int precision, int scale)
            throws Exception {
        Field field = findField(type, name);
        assertEquals(BigDecimal.class, field.getType());
        Column column = field.getAnnotation(Column.class);
        assertEquals(precision, column.precision());
        assertEquals(scale, column.scale());
    }
}
