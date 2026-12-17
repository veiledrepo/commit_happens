package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.service.CatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CatalogController {
    private final CatalogService catalog;
    public CatalogController(CatalogService catalog) { this.catalog=catalog; }
    @GetMapping("/locations") public List<LocationResponse> locations() { return catalog.locations(); }
    @GetMapping("/locations/{id}") public LocationResponse location(@PathVariable Long id) { return catalog.location(id); }
    @PostMapping("/locations") @ResponseStatus(HttpStatus.CREATED)
    public LocationResponse createLocation(@Valid @RequestBody LocationRequest request) { return catalog.createLocation(request); }
    @PutMapping("/locations/{id}") public LocationResponse updateLocation(@PathVariable Long id,@Valid @RequestBody LocationRequest request) { return catalog.updateLocation(id,request); }
    @DeleteMapping("/locations/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLocation(@PathVariable Long id) { catalog.deleteLocation(id); }

    @GetMapping("/products") public List<ProductResponse> products() { return catalog.products(); }
    @GetMapping("/products/{id}") public ProductResponse product(@PathVariable Long id) { return catalog.product(id); }
    @PostMapping("/products") @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(@Valid @RequestBody ProductRequest request) { return catalog.createProduct(request); }
    @PutMapping("/products/{id}") public ProductResponse updateProduct(@PathVariable Long id,@Valid @RequestBody ProductRequest request) { return catalog.updateProduct(id,request); }
    @DeleteMapping("/products/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long id) { catalog.deleteProduct(id); }
}
