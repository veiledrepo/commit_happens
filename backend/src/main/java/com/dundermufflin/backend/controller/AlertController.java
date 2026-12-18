package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.service.ShipmentService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {
    private final ShipmentService shipments;
    public AlertController(ShipmentService shipments) { this.shipments=shipments; }
    public record Alert(Long shipmentId,String trackingNumber,String type,String message) {}
    @GetMapping public List<Alert> list() {
        return shipments.list().stream().filter(s -> s.delayed())
            .map(s -> new Alert(s.id(),s.trackingNumber(),"DELAYED","Shipment is delayed: "+s.trackingNumber())).toList();
    }
}
