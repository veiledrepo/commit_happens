package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.ApiDtos.*;
import com.dundermufflin.backend.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api")
public class InventoryController {
    private final StockService stock;
    private final ShipmentService shipments;
    public InventoryController(StockService stock, ShipmentService shipments) { this.stock=stock; this.shipments=shipments; }
    @GetMapping("/inventory") public List<InventoryResponse> list() { return stock.list(); }
    @GetMapping("/inventory/{productId}") public InventoryResponse get(@PathVariable Long productId) { return stock.get(productId); }
    @PutMapping("/inventory/{productId}") public InventoryResponse update(@PathVariable Long productId,@Valid @RequestBody InventoryRequest request) { return stock.upsert(productId,request); }
    @PostMapping("/restock-shipments") @ResponseStatus(HttpStatus.CREATED)
    public ShipmentResponse restock(@Valid @RequestBody RestockRequest request) { return shipments.restock(request); }
}
