package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.service.PartnerService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {
    private final PartnerService service;
    public CustomerController(PartnerService service) { this.service=service; }

    @GetMapping
    public List<CustomerResponse> list() { return service.customers().stream().map(CustomerResponse::from).toList(); }

    @GetMapping("/{id}")
    public CustomerResponse get(@PathVariable Long id) { return CustomerResponse.from(service.customer(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse create(@Valid @RequestBody CustomerRequest request) {
        return CustomerResponse.from(service.createCustomer(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public CustomerResponse update(@PathVariable Long id,@Valid @RequestBody CustomerRequest request) {
        return CustomerResponse.from(service.updateCustomer(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.deleteCustomer(id); }

}
