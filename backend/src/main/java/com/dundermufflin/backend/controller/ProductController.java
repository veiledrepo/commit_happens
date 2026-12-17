package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.service.ProductManagementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductManagementService service;
    public ProductController(ProductManagementService service) { this.service=service; }

    @GetMapping
    public List<ProductStockResponse> list() { return service.list().stream().map(ProductStockResponse::from).toList(); }

    @GetMapping("/{id}")
    public ProductStockResponse get(@PathVariable Long id) { return ProductStockResponse.from(service.get(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductStockResponse create(@Valid @RequestBody ProductWriteRequest request) {
        return ProductStockResponse.from(service.create(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public ProductStockResponse update(@PathVariable Long id,@Valid @RequestBody ProductWriteRequest request) {
        return ProductStockResponse.from(service.update(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }

}
