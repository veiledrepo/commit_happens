package com.dundermufflin.backend.controller;

import com.dundermufflin.backend.dto.BusinessDtos;
import com.dundermufflin.backend.dto.BusinessDtos.*;
import com.dundermufflin.backend.entity.StockMovementType;
import com.dundermufflin.backend.exception.ApiException;
import com.dundermufflin.backend.service.HistoryService;
import com.dundermufflin.backend.service.StockService;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/stock-movements")
public class StockMovementController {
    private final HistoryService history;
    private final StockService stock;
    public StockMovementController(HistoryService history,StockService stock) { this.history=history; this.stock=stock; }

    @GetMapping
    public ResponseEntity<List<StockMovementResponse>> list(@RequestParam(required=false) Long productId,
            @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="100") int size) {
        if (page<0 || size<1 || size>200 || (productId!=null && productId<=0))
            throw ApiException.badRequest("Use page >= 0, size 1–200 and a positive productId");
        var result=history.stockMovements(productId,PageRequest.of(page,size));
        return ResponseEntity.ok().header("X-Total-Count",Long.toString(result.getTotalElements()))
                .body(result.getContent().stream().map(StockMovementResponse::from).toList());
    }

    @GetMapping("/{id}")
    public StockMovementResponse get(@PathVariable Long id) { return StockMovementResponse.from(history.stockMovement(id)); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StockMovementResponse adjust(@Valid @RequestBody StockAdjustmentRequest request) {
        if (request.type()!=null && BusinessDtos.parse(StockMovementType.class,request.type())!=StockMovementType.ADJUSTMENT)
            throw ApiException.badRequest("Only Adjustment movements can be created manually");
        return StockMovementResponse.from(stock.adjustStock(request.productId(),request.quantity(),request.reason()));
    }
}
