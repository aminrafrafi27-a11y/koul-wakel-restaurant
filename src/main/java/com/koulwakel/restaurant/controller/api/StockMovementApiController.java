package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.stock.StockMovementRequest;
import com.koulwakel.restaurant.dto.stock.StockMovementResponse;
import com.koulwakel.restaurant.entity.enums.MovementType;
import com.koulwakel.restaurant.service.StockService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@Tag(name = "5. Stock - Mouvements")
@RestController
@RequestMapping("/api/stock-movements")
@RequiredArgsConstructor
public class StockMovementApiController {

    private final StockService stockService;

    @Operation(summary = "Historique des mouvements (filtres : ingrédient, type, période)")
    @GetMapping
    public PageResponse<StockMovementResponse> search(
            @RequestParam(required = false) Long ingredientId,
            @RequestParam(required = false) MovementType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @ParameterObject @PageableDefault(size = 30, sort = "movementDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return stockService.searchMovements(ingredientId, type, from, to, pageable);
    }

    @Operation(summary = "Consulter un mouvement")
    @GetMapping("/{id}")
    public StockMovementResponse findById(@PathVariable Long id) {
        return stockService.findMovement(id);
    }

    @Operation(summary = "Enregistrer une entrée ou une sortie de stock",
            description = "Une sortie est refusée (409) si la quantité disponible est insuffisante.")
    @PostMapping
    public ResponseEntity<StockMovementResponse> record(@Valid @RequestBody StockMovementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(stockService.recordMovement(request));
    }
}
