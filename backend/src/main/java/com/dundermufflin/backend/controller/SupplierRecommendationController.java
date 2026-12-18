package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.service.SupplierRecommendationService;
import com.dundermufflin.backend.service.SupplierRecommendationService.Recommendations;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierRecommendationController {
    private final SupplierRecommendationService recommendations;
    public SupplierRecommendationController(SupplierRecommendationService recommendations) { this.recommendations=recommendations; }
    @GetMapping("/recommendations")
    public Recommendations recommend(@RequestParam Long productId,
        @RequestParam(defaultValue="BALANCED") String mode,
        @RequestParam(required=false) Integer requiredQuantity,
        @RequestParam(required=false) Integer deadlineDays) {
        return recommendations.recommend(productId,mode,requiredQuantity,deadlineDays);
    }
}
