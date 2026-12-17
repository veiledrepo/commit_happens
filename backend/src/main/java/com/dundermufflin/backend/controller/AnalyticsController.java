package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.AnalyticsDtos.*;
import com.dundermufflin.backend.service.AnalyticsService;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {
    private final AnalyticsService analytics;
    public AnalyticsController(AnalyticsService analytics) { this.analytics = analytics; }

    @GetMapping("/dashboard")
    public Dashboard dashboard() { return analytics.dashboard(); }
    @GetMapping("/inventory")
    public List<InventoryForecast> inventory() { return analytics.inventory(); }
    @GetMapping("/inventory/{productId}")
    public InventoryForecast inventory(@PathVariable Long productId) { return analytics.inventory(productId); }
    @GetMapping("/alerts")
    public List<OperationalAlert> alerts() { return analytics.alerts(); }
}
