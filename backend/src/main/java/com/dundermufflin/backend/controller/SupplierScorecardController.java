package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.SupplierScorecardDtos.*;
import com.dundermufflin.backend.service.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/suppliers")
public class SupplierScorecardController {
    private final SupplierScorecardService scores;
    private final SupplierOfferingService offerings;
    public SupplierScorecardController(SupplierScorecardService scores, SupplierOfferingService offerings) {
        this.scores=scores; this.offerings=offerings;
    }
    @GetMapping("/scorecard")
    public List<Scorecard> scorecard(@RequestParam(required=false) Long productId,
                                    @RequestParam(defaultValue="reliability") String sortBy,
                                    @RequestParam(defaultValue="desc") String order) {
        return scores.list(productId,sortBy,order);
    }
    @GetMapping("/{id}/scorecard")
    public Scorecard scorecard(@PathVariable Long id,@RequestParam(required=false) Long productId) { return scores.get(id,productId); }
    @GetMapping("/{id}/products")
    public List<Offering> products(@PathVariable Long id) { return offerings.list(id); }
    @PutMapping("/{id}/products/{productId}")
    public Offering offering(@PathVariable Long id,@PathVariable Long productId,@Valid @RequestBody OfferingRequest request) {
        return offerings.upsert(id,productId,request);
    }
}
