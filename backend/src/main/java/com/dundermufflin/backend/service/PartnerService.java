package com.dundermufflin.backend.service;

import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class PartnerService {
    private final CustomerRepository customers;
    private final SupplierRepository suppliers;
    private final PurchaseOrderRepository purchaseOrders;
    private final CatalogService catalog;

    public PartnerService(CustomerRepository customers, SupplierRepository suppliers,
                          PurchaseOrderRepository purchaseOrders, CatalogService catalog) {
        this.customers = customers; this.suppliers = suppliers; this.purchaseOrders = purchaseOrders; this.catalog = catalog;
    }

    // Null means unchanged on an update. Empty optional text clears it.
    public record CustomerCommand(String name, String contact, String email, String phone,
                                  String city, String address, String postalCode,
                                  Long locationId, CustomerStatus status, String notes) {}
    public record SupplierCommand(String name, String contact, String email, String phone,
                                  String city, String address, String postalCode, Long locationId,
                                  Integer leadTimeDays, SupplierStatus status, String notes) {}

    public List<Customer> customers() { return customers.findAllByOrderByIdAsc(); }
    public List<Supplier> suppliers() { return suppliers.findAllByOrderByIdAsc(); }

    public Customer customer(Long id) {
        return customers.findById(id).orElseThrow(() -> ApiException.notFound("Customer not found: " + id));
    }

    public Supplier supplier(Long id) {
        return suppliers.findById(id).orElseThrow(() -> ApiException.notFound("Supplier not found: " + id));
    }

    @Transactional
    public Customer createCustomer(CustomerCommand command) {
        Customer c = new Customer();
        apply(c, command, true);
        return customers.saveAndFlush(c);
    }

    @Transactional
    public Customer updateCustomer(Long id, CustomerCommand command) {
        Customer c = customers.findLockedById(id).orElseThrow(() -> ApiException.notFound("Customer not found: " + id));
        apply(c, command, false);
        return customers.saveAndFlush(c);
    }

    @Transactional
    public void deleteCustomer(Long id) {
        Customer c = customers.findLockedById(id).orElseThrow(() -> ApiException.notFound("Customer not found: " + id));
        customers.delete(c);
        customers.flush(); // FK violations are translated by the existing exception handler.
    }

    @Transactional
    public Supplier createSupplier(SupplierCommand command) {
        Supplier s = new Supplier();
        apply(s, command, true);
        return suppliers.saveAndFlush(s);
    }

    @Transactional
    public Supplier updateSupplier(Long id, SupplierCommand command) {
        Supplier s = suppliers.findLockedById(id).orElseThrow(() -> ApiException.notFound("Supplier not found: " + id));
        apply(s, command, false);
        return suppliers.saveAndFlush(s);
    }

    @Transactional
    public void deleteSupplier(Long id) {
        Supplier s = suppliers.findLockedById(id).orElseThrow(() -> ApiException.notFound("Supplier not found: " + id));
        suppliers.delete(s);
        suppliers.flush();
    }

    // Return null when there is no measured delivery history; never invent an on-time rate.
    public Double supplierOnTimeRate(Long supplierId) {
        supplier(supplierId);
        List<PurchaseOrder> completed = purchaseOrders.findBySupplierIdOrderByIdDesc(supplierId).stream()
                .filter(p -> p.getStatus() == PurchaseOrderStatus.RECEIVED
                        && p.getExpectedDate() != null && p.getReceivedAt() != null).toList();
        if (completed.isEmpty()) return null;
        long onTime = completed.stream().filter(p -> !p.getReceivedAt().toLocalDate().isAfter(p.getExpectedDate())).count();
        return Math.round(1000.0 * onTime / completed.size()) / 10.0;
    }

    private void apply(Customer c, CustomerCommand r, boolean create) {
        if (create || r.name() != null) c.setName(ServiceChecks.required(r.name(), "Customer name", 150));
        if (r.contact() != null) c.setContact(ServiceChecks.optional(r.contact(), "Contact", 150));
        if (r.email() != null) c.setEmail(ServiceChecks.optional(r.email(), "Email", 254));
        if (r.phone() != null) c.setPhone(ServiceChecks.optional(r.phone(), "Phone", 40));
        if (r.city() != null) c.setCity(ServiceChecks.optional(r.city(), "City", 100));
        if (r.address() != null) c.setAddress(ServiceChecks.optional(r.address(), "Address", 2000));
        if (r.postalCode() != null) c.setPostalCode(ServiceChecks.optional(r.postalCode(), "Postal code", 20));
        if (r.locationId() != null) { catalog.requireLocation(r.locationId()); c.setLocationId(r.locationId()); }
        if (r.status() != null) c.setStatus(r.status());
        if (r.notes() != null) c.setNotes(ServiceChecks.optional(r.notes(), "Notes", 2000));
    }

    private void apply(Supplier s, SupplierCommand r, boolean create) {
        if (create || r.name() != null) s.setName(ServiceChecks.required(r.name(), "Supplier name", 150));
        if (r.contact() != null) s.setContact(ServiceChecks.optional(r.contact(), "Contact", 150));
        if (r.email() != null) s.setEmail(ServiceChecks.optional(r.email(), "Email", 254));
        if (r.phone() != null) s.setPhone(ServiceChecks.optional(r.phone(), "Phone", 40));
        if (r.city() != null) s.setCity(ServiceChecks.optional(r.city(), "City", 100));
        if (r.address() != null) s.setAddress(ServiceChecks.optional(r.address(), "Address", 2000));
        if (r.postalCode() != null) s.setPostalCode(ServiceChecks.optional(r.postalCode(), "Postal code", 20));
        if (r.locationId() != null) { catalog.requireLocation(r.locationId()); s.setLocationId(r.locationId()); }
        if (r.leadTimeDays() != null) s.setLeadTimeDays(ServiceChecks.nonNegative(r.leadTimeDays(), "Lead time"));
        if (r.status() != null) s.setStatus(r.status());
        if (r.notes() != null) s.setNotes(ServiceChecks.optional(r.notes(), "Notes", 2000));
    }
}
