package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.service.FleetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/drivers")
public class DriverController {
    private final FleetService service;
    public DriverController(FleetService service) { this.service=service; }

    @GetMapping
    public List<DriverResponse> list() { return service.drivers().stream().map(DriverResponse::from).toList(); }

    @GetMapping("/{id}")
    public DriverResponse get(@PathVariable Long id) { return DriverResponse.from(service.driver(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DriverResponse create(@Valid @RequestBody DriverRequest request) {
        return DriverResponse.from(service.createDriver(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public DriverResponse update(@PathVariable Long id,@Valid @RequestBody DriverRequest request) {
        return DriverResponse.from(service.updateDriver(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.deleteDriver(id); }

    @GetMapping("/available")
    public List<DriverResponse> available() {
        return service.availableDrivers().stream().map(DriverResponse::from).toList();
    }
}
