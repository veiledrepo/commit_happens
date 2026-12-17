package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.entity.CustomerOrderStatus;
import com.dundermufflin.backend.dto.BusinessDtos;
import com.dundermufflin.backend.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    public OrderController(OrderService service) { this.service=service; }

    @GetMapping
    public List<OrderResponse> list() { return service.list().stream().map(OrderResponse::from).toList(); }

    @GetMapping("/{id}")
    public OrderResponse get(@PathVariable Long id) { return OrderResponse.from(service.get(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody OrderRequest request) {
        return OrderResponse.from(service.create(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public OrderResponse update(@PathVariable Long id,@Valid @RequestBody OrderRequest request) {
        return OrderResponse.from(service.update(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.delete(id); }

    @RequestMapping(value="/{id}/status",method={RequestMethod.PUT,RequestMethod.PATCH})
    public OrderResponse status(@PathVariable Long id,@Valid @RequestBody BusinessStatusRequest request) {
        return OrderResponse.from(service.setStatus(id,BusinessDtos.parse(CustomerOrderStatus.class,request.status())));
    }
}
