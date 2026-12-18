package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.service.SupplierScorecardViewService;
import com.dundermufflin.backend.service.SupplierScorecardViewService.View;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierScorecardViewController {
    private final SupplierScorecardViewService service;
    public SupplierScorecardViewController(SupplierScorecardViewService service) { this.service=service; }
    @GetMapping("/scorecard/view")
    public View view(@RequestParam(required=false) Long productId,
        @RequestParam(defaultValue="RELIABILITY") String sortBy,
        @RequestParam(defaultValue="DESC") String order,
        @RequestParam(required=false) Integer needByDays,
        @RequestParam(required=false) Integer requiredQuantity) {
        return service.view(productId,sortBy,order,needByDays,requiredQuantity);
    }
}
