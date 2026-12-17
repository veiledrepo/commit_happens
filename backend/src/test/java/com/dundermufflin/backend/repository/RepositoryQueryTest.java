package com.dundermufflin.backend.repository;

import jakarta.persistence.LockModeType;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.core.support.DefaultRepositoryMetadata;
import org.springframework.data.repository.query.parser.PartTree;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RepositoryQueryTest {
    private static final List<Class<?>> REPOSITORIES = List.of(
            CustomerRepository.class, SupplierRepository.class,
            DriverRepository.class, VehicleRepository.class,
            CustomerOrderRepository.class, PurchaseOrderRepository.class,
            StockMovementRepository.class, ShipmentStatusHistoryRepository.class,
            ProductRepository.class, LocationRepository.class, InventoryRepository.class,
            ShipmentRepository.class, ShipmentTrackingRepository.class);

    @Test
    void allDerivedQueryPropertiesAndArgumentsResolve() {
        for (Class<?> repository : REPOSITORIES) {
            Class<?> domain = new DefaultRepositoryMetadata(repository).getDomainType();
            for (Method method : repository.getDeclaredMethods()) {
                String name = method.getName();
                if (method.isAnnotationPresent(Query.class)
                        || name.equals("save") || name.equals("findById")) continue;
                PartTree parsed = assertDoesNotThrow(() -> new PartTree(name, domain),
                        repository.getSimpleName() + "." + name);
                int expectedArguments = parsed.getParts().stream()
                        .mapToInt(part -> part.getNumberOfArguments()).sum();
                long arguments = Arrays.stream(method.getParameterTypes())
                        .filter(type -> !Pageable.class.isAssignableFrom(type)).count();
                assertEquals(expectedArguments, arguments, method.toString());
            }
        }
    }

    @Test
    void lockingQueriesUsePessimisticWrite() throws Exception {
        for (Class<?> repository : List.of(CustomerRepository.class, SupplierRepository.class,
                DriverRepository.class, VehicleRepository.class, CustomerOrderRepository.class,
                PurchaseOrderRepository.class, ProductRepository.class, ShipmentRepository.class)) {
            Method method = repository.getMethod("findLockedById", Long.class);
            assertEquals(LockModeType.PESSIMISTIC_WRITE, method.getAnnotation(Lock.class).value());
            assertNotNull(method.getAnnotation(Query.class));
        }
    }

    @Test
    void auditRepositoriesDoNotExposeDeletionOrBulkUpdates() {
        for (Class<?> repository : List.of(StockMovementRepository.class, ShipmentStatusHistoryRepository.class)) {
            assertTrue(Arrays.stream(repository.getMethods()).noneMatch(method ->
                    method.getName().startsWith("delete") || method.getName().startsWith("update")
                    || method.getName().equals("saveAll")));
        }
    }
}
