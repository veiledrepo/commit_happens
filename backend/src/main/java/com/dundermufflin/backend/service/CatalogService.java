package com.dundermufflin.backend.service;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.entity.*;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Locale;

@Service
public class CatalogService {
    private final LocationRepository locations;
    private final ProductRepository products;
    private final InventoryRepository inventory;

    public CatalogService(LocationRepository locations, ProductRepository products, InventoryRepository inventory) {
        this.locations = locations; this.products = products; this.inventory = inventory;
    }

    @Transactional(readOnly = true)
    public List<LocationResponse> locations() { return locations.findAll().stream().map(CatalogService::locationDto).toList(); }
    @Transactional(readOnly = true)
    public LocationResponse location(Long id) { return locationDto(requireLocation(id)); }
    @Transactional
    public LocationResponse createLocation(LocationRequest req) {
        Location loc = new Location(); apply(loc, req); return locationDto(locations.save(loc));
    }
    @Transactional
    public LocationResponse updateLocation(Long id, LocationRequest req) {
        Location loc = requireLocation(id); apply(loc, req); return locationDto(locations.save(loc));
    }
    @Transactional
    public void deleteLocation(Long id) { locations.delete(requireLocation(id)); locations.flush(); }

    @Transactional(readOnly = true)
    public List<ProductResponse> products() { return products.findAll().stream().map(CatalogService::productDto).toList(); }
    @Transactional(readOnly = true)
    public ProductResponse product(Long id) { return productDto(requireProduct(id)); }
    @Transactional
    public ProductResponse createProduct(ProductRequest req) {
        if (products.findBySkuIgnoreCase(req.sku().trim()).isPresent()) throw ApiException.conflict("SKU already exists");
        Product p = new Product(); apply(p, req);
        p = products.saveAndFlush(p);
        inventory.save(emptyInventory(p.getId()));
        return productDto(p);
    }
    @Transactional
    public ProductResponse updateProduct(Long id, ProductRequest req) {
        Product p = lockProduct(id);
        if (products.existsBySkuIgnoreCaseAndIdNot(req.sku().trim(), id)) throw ApiException.conflict("SKU already exists");
        apply(p, req); return productDto(products.save(p));
    }
    @Transactional
    public void deleteProduct(Long id) {
        Product p = lockProduct(id);
        inventory.findById(id).ifPresent(i -> {
            if (i.getOnHand() > 0) throw ApiException.conflict("Cannot delete a product with stock");
            inventory.delete(i); inventory.flush();
        });
        products.delete(p); products.flush();
    }

    Location requireLocation(Long id) {
        if (id == null) throw ApiException.badRequest("Location ID is required");
        return locations.findById(id).orElseThrow(() -> ApiException.notFound("Location not found: " + id));
    }
    Product requireProduct(Long id) {
        if (id == null) throw ApiException.badRequest("Product ID is required");
        return products.findById(id).orElseThrow(() -> ApiException.notFound("Product not found: " + id));
    }
    Product lockProduct(Long id) {
        if (id == null) throw ApiException.badRequest("Product ID is required");
        return products.findLockedById(id).orElseThrow(() -> ApiException.notFound("Product not found: " + id));
    }
    static Inventory emptyInventory(Long productId) {
        Inventory i = new Inventory();
        i.setProductId(productId); i.setOnHand(0); i.setDailyUse(0.0); i.setLeadTimeDays(5); i.setUpdatedAt(UtcTime.now());
        return i;
    }
    private static void apply(Location l, LocationRequest r) {
        if (!Double.isFinite(r.latitude()) || !Double.isFinite(r.longitude())) throw ApiException.badRequest("Coordinates must be finite");
        l.setName(r.name().trim()); l.setType(r.type().trim().toUpperCase(Locale.ROOT)); l.setAddress(r.address());
        l.setLatitude(r.latitude()); l.setLongitude(r.longitude());
        if (r.city()!=null) l.setCity(ServiceChecks.optional(r.city(),"City",100));
        if (r.state()!=null) l.setState(ServiceChecks.optional(r.state(),"State",100));
        if (r.postalCode()!=null) l.setPostalCode(ServiceChecks.optional(r.postalCode(),"Postal code",20));
        if (r.countryCode()!=null) {
            String country=ServiceChecks.optional(r.countryCode(),"Country code",2);
            l.setCountryCode(country==null?null:country.toUpperCase(Locale.ROOT));
        }
        if (r.active()!=null) l.setActive(r.active());
    }
    private static void apply(Product p, ProductRequest r) {
        p.setName(r.name().trim()); p.setSku(r.sku().trim().toUpperCase(Locale.ROOT)); p.setUnit(r.unit());
    }
    static LocationResponse locationDto(Location l) {
        return new LocationResponse(l.getId(), l.getName(), l.getType(), l.getAddress(), l.getLatitude(), l.getLongitude(), l.getCity(), l.getState(), l.getPostalCode(), l.getCountryCode(), l.getActive());
    }
    static ProductResponse productDto(Product p) { return new ProductResponse(p.getId(), p.getName(), p.getSku(), p.getUnit()); }
}
