package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.service.FleetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {
    private final FleetService service;
    public VehicleController(FleetService service) { this.service=service; }

    @GetMapping
    public List<VehicleResponse> list() { return service.vehicles().stream().map(VehicleResponse::from).toList(); }

    @GetMapping("/{id}")
    public VehicleResponse get(@PathVariable Long id) { return VehicleResponse.from(service.vehicle(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse create(@Valid @RequestBody VehicleRequest request) {
        return VehicleResponse.from(service.createVehicle(request.command()));
    }

    @RequestMapping(value="/{id}",method={RequestMethod.PUT,RequestMethod.PATCH})
    public VehicleResponse update(@PathVariable Long id,@Valid @RequestBody VehicleRequest request) {
        return VehicleResponse.from(service.updateVehicle(id,request.command()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) { service.deleteVehicle(id); }

    @GetMapping("/available")
    public List<VehicleResponse> available() {
        return service.availableVehicles().stream().map(VehicleResponse::from).toList();
    }
}
