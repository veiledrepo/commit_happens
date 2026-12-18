package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.entity.PurchaseOrderStatus;
import com.dundermufflin.backend.dto.BusinessDtos;
import com.dundermufflin.backend.service.PurchaseOrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/purchase-orders")
public class PurchaseOrderController {
    private final PurchaseOrderService service;
    public PurchaseOrderController(PurchaseOrderService service) { this.service=service; }

    @GetMapping
    public List<PurchaseResponse> list() { return service.list().stream().map(PurchaseResponse::from).toList(); }

    @GetMapping("/{id}")
    public PurchaseResponse get(@PathVariable Long id) { return PurchaseResponse.from(service.get(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PurchaseResponse create(@Valid @RequestBody PurchaseRequest request) {
        return PurchaseResponse.from(service.create(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public PurchaseResponse update(@PathVariable Long id,@Valid @RequestBody PurchaseRequest request) {
        return PurchaseResponse.from(service.update(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }

    @RequestMapping(value="/{id}/status",method={RequestMethod.PUT,RequestMethod.PATCH})
    public PurchaseResponse status(@PathVariable Long id,@Valid @RequestBody BusinessStatusRequest request) {
        return PurchaseResponse.from(service.setStatus(id,BusinessDtos.parse(PurchaseOrderStatus.class,request.status())));
    }
    @PostMapping("/{id}/receive")
    public PurchaseResponse receive(@PathVariable Long id,@Valid @RequestBody ReceiptRequest request) {
        return PurchaseResponse.from(service.receive(id,request.received()));
    }
}
