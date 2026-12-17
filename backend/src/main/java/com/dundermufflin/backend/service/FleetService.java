package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@Transactional(readOnly = true)
public class FleetService {
    private static final List<ShipmentStatus> ACTIVE = List.of(ShipmentStatus.IN_TRANSIT, ShipmentStatus.DELAYED);
    private final DriverRepository drivers;
    private final VehicleRepository vehicles;
    private final ShipmentRepository shipments;
    private final CatalogService catalog;

    public FleetService(DriverRepository drivers, VehicleRepository vehicles, ShipmentRepository shipments, CatalogService catalog) {
        this.drivers = drivers; this.vehicles = vehicles; this.shipments = shipments; this.catalog = catalog;
    }

    public record DriverCommand(String name, String phone, String licence, LocalDate licenceExpiry,
                                DriverStatus status, String notes) {}
    public record VehicleCommand(String reg, VehicleType type, BigDecimal capacityKg, LocalDate maintenanceDue,
                                 LocalDate lastMaintenanceDate, VehicleStatus status, String notes) {}

    public List<Driver> drivers() { return drivers.findAllByOrderByIdAsc(); }
    public List<Vehicle> vehicles() { return vehicles.findAllByOrderByIdAsc(); }
    public List<Driver> availableDrivers() {
        return drivers.findByStatusOrderByIdAsc(DriverStatus.AVAILABLE).stream()
                .filter(d -> d.getLicenceExpiry() == null || !d.getLicenceExpiry().isBefore(today())).toList();
    }
    public List<Vehicle> availableVehicles() {
        return vehicles.findByStatusOrderByIdAsc(VehicleStatus.AVAILABLE).stream()
                .filter(v -> v.getMaintenanceDue() == null || v.getMaintenanceDue().isAfter(today())).toList();
    }

    public Driver driver(Long id) {
        return drivers.findById(id).orElseThrow(() -> ApiException.notFound("Driver not found: " + id));
    }
    public Vehicle vehicle(Long id) {
        return vehicles.findById(id).orElseThrow(() -> ApiException.notFound("Vehicle not found: " + id));
    }
    private Driver lockDriver(Long id) {
        return drivers.findLockedById(id).orElseThrow(() -> ApiException.notFound("Driver not found: " + id));
    }
    private Vehicle lockVehicle(Long id) {
        return vehicles.findLockedById(id).orElseThrow(() -> ApiException.notFound("Vehicle not found: " + id));
    }

    @Transactional
    public Driver createDriver(DriverCommand r) {
        Driver d = new Driver(); apply(d, r, true); return drivers.saveAndFlush(d);
    }
    @Transactional
    public Driver updateDriver(Long id, DriverCommand r) {
        Driver d = lockDriver(id); apply(d, r, false); return drivers.saveAndFlush(d);
    }
    @Transactional
    public Vehicle createVehicle(VehicleCommand r) {
        Vehicle v = new Vehicle(); apply(v, r, true); return vehicles.saveAndFlush(v);
    }
    @Transactional
    public Vehicle updateVehicle(Long id, VehicleCommand r) {
        Vehicle v = lockVehicle(id); apply(v, r, false); return vehicles.saveAndFlush(v);
    }

    @Transactional
    public void deleteDriver(Long id) {
        Driver d = lockDriver(id);
        if (shipments.existsByDriverIdAndStatusIn(id, ACTIVE)) throw ApiException.conflict("Driver has an active shipment");
        drivers.delete(d); drivers.flush();
    }
    @Transactional
    public void deleteVehicle(Long id) {
        Vehicle v = lockVehicle(id);
        if (shipments.existsByVehicleIdAndStatusIn(id, ACTIVE)) throw ApiException.conflict("Vehicle has an active shipment");
        vehicles.delete(v); vehicles.flush();
    }

    private void apply(Driver d, DriverCommand r, boolean create) {
        if (create || r.name() != null) d.setName(ServiceChecks.required(r.name(), "Driver name", 150));
        if (r.phone() != null) d.setPhone(ServiceChecks.optional(r.phone(), "Phone", 40));
        if (r.licence() != null) {
            String licence = ServiceChecks.optional(r.licence(), "Licence", 80);
            if (licence != null) {
                licence = licence.toUpperCase(Locale.ROOT);
                boolean duplicate = create ? drivers.findByLicenceIgnoreCase(licence).isPresent()
                        : drivers.existsByLicenceIgnoreCaseAndIdNot(licence, d.getId());
                if (duplicate) throw ApiException.conflict("Licence already exists");
            }
            d.setLicence(licence);
        }
        if (r.licenceExpiry() != null) d.setLicenceExpiry(r.licenceExpiry());
        if (r.status() != null) {
            boolean assigned = !create && shipments.existsByDriverIdAndStatusIn(d.getId(), ACTIVE);
            if (assigned != (r.status() == DriverStatus.ON_DELIVERY))
                throw ApiException.conflict("Driver delivery status is controlled by shipment assignment");
            d.setStatus(r.status());
        }
        if (r.notes() != null) d.setNotes(ServiceChecks.optional(r.notes(), "Notes", 2000));
    }

    private void apply(Vehicle v, VehicleCommand r, boolean create) {
        if (create || r.reg() != null) {
            String reg = ServiceChecks.required(r.reg(), "Registration", 60).toUpperCase(Locale.ROOT);
            boolean duplicate = create ? vehicles.findByRegistrationNumberIgnoreCase(reg).isPresent()
                    : vehicles.existsByRegistrationNumberIgnoreCaseAndIdNot(reg, v.getId());
            if (duplicate) throw ApiException.conflict("Registration already exists");
            v.setRegistrationNumber(reg);
        }
        if (r.type() != null) v.setType(r.type());
        if (r.capacityKg() != null) v.setCapacityKg(ServiceChecks.decimal(r.capacityKg(), "Capacity", 12, 3, true));
        if (r.maintenanceDue() != null) v.setMaintenanceDue(r.maintenanceDue());
        if (r.lastMaintenanceDate() != null) v.setLastMaintenanceDate(r.lastMaintenanceDate());
        if (r.status() != null) {
            boolean assigned = !create && shipments.existsByVehicleIdAndStatusIn(v.getId(), ACTIVE);
            if (assigned != (r.status() == VehicleStatus.ON_DELIVERY))
                throw ApiException.conflict("Vehicle delivery status is controlled by shipment assignment");
            v.setStatus(r.status());
        }
        if (r.notes() != null) v.setNotes(ServiceChecks.optional(r.notes(), "Notes", 2000));
    }

    // Caller holds the shipment lock. Fleet locks always follow shipment, driver, vehicle order.
    @Transactional
    void assign(Shipment s, Long driverId, Long vehicleId) {
        if (s.getStatus() == ShipmentStatus.DELIVERED) throw ApiException.conflict("Shipment already delivered");
        if (driverId == null || vehicleId == null) throw ApiException.badRequest("Driver and vehicle are required");
        if (Objects.equals(s.getDriverId(), driverId) && Objects.equals(s.getVehicleId(), vehicleId)) return;
        if (s.getDriverId() != null || s.getVehicleId() != null)
            throw ApiException.conflict("Shipment already has an assignment");

        Driver d = lockDriver(driverId);
        Vehicle v = lockVehicle(vehicleId);
        if (d.getStatus() != DriverStatus.AVAILABLE || shipments.existsByDriverIdAndStatusIn(driverId, ACTIVE))
            throw ApiException.conflict("Driver is not available");
        if (v.getStatus() != VehicleStatus.AVAILABLE || shipments.existsByVehicleIdAndStatusIn(vehicleId, ACTIVE))
            throw ApiException.conflict("Vehicle is not available");
        if (d.getLicenceExpiry() != null && d.getLicenceExpiry().isBefore(today()))
            throw ApiException.conflict("Driver licence has expired");
        if (v.getMaintenanceDue() != null && !v.getMaintenanceDue().isAfter(today()))
            throw ApiException.conflict("Vehicle maintenance is due");
        Product product = catalog.requireProduct(s.getProductId());
        if (v.getCapacityKg() != null && product.getUnitWeightKg() != null
                && product.getUnitWeightKg().multiply(BigDecimal.valueOf(s.getQuantity())).compareTo(v.getCapacityKg()) > 0)
            throw ApiException.conflict("Shipment exceeds vehicle capacity");
        d.setStatus(DriverStatus.ON_DELIVERY);
        v.setStatus(VehicleStatus.ON_DELIVERY);
        s.setDriverId(driverId);
        s.setVehicleId(vehicleId);
        drivers.save(d);
        vehicles.save(v);
    }

    // Keep historical IDs on completed shipments; release only if no other active assignment exists.
    @Transactional
    void release(Shipment s) {
        if (s.getDriverId() != null) {
            Driver d = lockDriver(s.getDriverId());
            if (d.getStatus() == DriverStatus.ON_DELIVERY
                    && !shipments.existsByDriverIdAndStatusInAndIdNot(d.getId(), ACTIVE, s.getId())) {
                d.setStatus(DriverStatus.AVAILABLE); drivers.save(d);
            }
        }
        if (s.getVehicleId() != null) {
            Vehicle v = lockVehicle(s.getVehicleId());
            if (v.getStatus() == VehicleStatus.ON_DELIVERY
                    && !shipments.existsByVehicleIdAndStatusInAndIdNot(v.getId(), ACTIVE, s.getId())) {
                v.setStatus(VehicleStatus.AVAILABLE); vehicles.save(v);
            }
        }
    }

    private static LocalDate today() { return LocalDate.now(ZoneOffset.UTC); }
}
