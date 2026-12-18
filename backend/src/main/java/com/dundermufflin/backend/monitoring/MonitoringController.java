package com.dundermufflin.backend.monitoring;

import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.monitoring.MonitoringDtos.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api/monitoring")
public class MonitoringController {
    private final MonitoringCoordinator coordinator;
    private final MonitoringStore store;
    private final InventoryMonitoringService service;
    public MonitoringController(MonitoringCoordinator coordinator,MonitoringStore store,InventoryMonitoringService service){
        this.coordinator=coordinator;this.store=store;this.service=service;
    }
    @GetMapping("/status") public Status status(){return coordinator.status();}
    @GetMapping("/alerts") public List<Alert> alerts(@RequestParam(defaultValue="OPEN")String status,@RequestParam(defaultValue="100")int limit){
        return store.alerts(validate(status,Set.of("OPEN","RESOLVED","ALL")),limit(limit));
    }
    @GetMapping("/history") public List<Run> history(@RequestParam(defaultValue="30")int limit){return store.history(limit(limit));}
    @PostMapping("/run") public Run run(){return coordinator.run("MANUAL");}
    @GetMapping("/recommendations") public List<Recommendation> recommendations(@RequestParam(defaultValue="PENDING")String status,@RequestParam(defaultValue="100")int limit){
        return store.recommendations(validate(status,Set.of("PENDING","APPROVED","SUPERSEDED","ALL")),limit(limit));
    }
    public record Approval(Long supplierId,Integer quantity) {}
    @PostMapping("/recommendations/{id}/approve") public Recommendation approve(@PathVariable long id,@RequestBody Approval approval){
        if(approval.supplierId()==null||approval.supplierId()<=0||approval.quantity()==null||approval.quantity()<=0)
            throw ApiException.badRequest("Positive supplierId and quantity are required");
        return service.approve(id,approval.supplierId(),approval.quantity());
    }
    private static int limit(int n){if(n<1||n>500)throw ApiException.badRequest("limit must be 1–500");return n;}
    private static String validate(String s,Set<String> allowed){
        s=s.toUpperCase(Locale.ROOT);if(!allowed.contains(s))throw ApiException.badRequest("Unsupported status");return s;
    }
}
