package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.entity.Supplier;
import com.dundermufflin.backend.service.PartnerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierController {
    private final PartnerService service;
    public SupplierController(PartnerService service) { this.service=service; }

    @GetMapping
    public List<SupplierResponse> list() { return service.suppliers().stream().map(this::dto).toList(); }

    @GetMapping("/{id}")
    public SupplierResponse get(@PathVariable Long id) { return dto(service.supplier(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplierResponse create(@Valid @RequestBody SupplierRequest request) {
        return dto(service.createSupplier(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public SupplierResponse update(@PathVariable Long id,@Valid @RequestBody SupplierRequest request) {
        return dto(service.updateSupplier(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.deleteSupplier(id); }

    private SupplierResponse dto(Supplier s) {
        return SupplierResponse.from(s,service.supplierOnTimeRate(s.getId()));
    }
}
