package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.service.ShipmentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/shipments")
public class ShipmentController {
    private final ShipmentService service;
    public ShipmentController(ShipmentService service) { this.service=service; }

    @GetMapping public List<ShipmentResponse> list() { return service.list(); }
    @GetMapping("/{id}") public ShipmentResponse get(@PathVariable Long id) { return service.get(id); }
    @GetMapping("/tracking-number/{number}") public ShipmentResponse getByTracking(@PathVariable String number) { return service.getByTracking(number); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public ShipmentResponse create(@Valid @RequestBody CreateShipmentRequest request) { return service.create(request); }
    @RequestMapping(value="/{id}/status",method={RequestMethod.PUT,RequestMethod.PATCH})
    public ShipmentResponse status(@PathVariable Long id,@Valid @RequestBody StatusRequest request) { return service.status(id,request.status()); }
    @RequestMapping(value="/{id}/location",method={RequestMethod.PUT,RequestMethod.PATCH,RequestMethod.POST})
    public ShipmentResponse location(@PathVariable Long id,@Valid @RequestBody LocationUpdate request) { return service.updateLocation(id,request); }
    @GetMapping("/{id}/tracking") public List<TrackingResponse> history(@PathVariable Long id) { return service.history(id); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void cancel(@PathVariable Long id) { service.cancel(id); }
    @PostMapping("/{id}/simulate-step") public ShipmentResponse simulate(@PathVariable Long id) { return service.simulateStep(id); }
}
