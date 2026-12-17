package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.order.OrderRequest;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.dto.order.OrderStatusRequest;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.service.OrderService;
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
import java.util.List;

@Tag(name = "3. Commandes")
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderApiController {

    private final OrderService orderService;

    @Operation(summary = "Rechercher des commandes",
            description = "Filtres facultatifs : statut, type, période, client, texte (numéro, nom ou téléphone du client).")
    @GetMapping
    public PageResponse<OrderResponse> search(
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) OrderType type,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20, sort = "orderDate", direction = Sort.Direction.DESC) Pageable pageable) {
        return orderService.search(status, type, from, to, customerId, q, pageable);
    }

    @Operation(summary = "Commandes en cours (suivi en temps réel)",
            description = "Toutes les commandes ni livrées ni annulées, les plus anciennes d'abord.")
    @GetMapping("/active")
    public List<OrderResponse> active() {
        return orderService.findActive();
    }

    @Operation(summary = "Consulter une commande (détail des plats, livraison)")
    @GetMapping("/{id}")
    public OrderResponse findById(@PathVariable Long id) {
        return orderService.findById(id);
    }

    @Operation(summary = "Retrouver une commande par son numéro (ex. CMD-261202-004)")
    @GetMapping("/number/{orderNumber}")
    public OrderResponse findByNumber(@PathVariable String orderNumber) {
        return orderService.findByNumber(orderNumber);
    }

    @Operation(summary = "Passer une commande",
            description = "SUR_PLACE : tableId obligatoire. LIVRAISON : delivery (adresse, téléphone) obligatoire. "
                    + "Client : customerId ou customer. Statut initial : EN_ATTENTE.")
    @PostMapping
    public ResponseEntity<OrderResponse> create(@Valid @RequestBody OrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.create(request));
    }

    @Operation(summary = "Modifier une commande en attente")
    @PutMapping("/{id}")
    public OrderResponse update(@PathVariable Long id, @Valid @RequestBody OrderRequest request) {
        return orderService.update(id, request);
    }

    @Operation(summary = "Changer le statut d'une commande",
            description = "Respecte le cycle de vie. CONFIRMEE déduit les ingrédients du stock (une seule fois) ; "
                    + "ANNULEE les réintègre.")
    @PatchMapping("/{id}/status")
    public OrderResponse changeStatus(@PathVariable Long id, @Valid @RequestBody OrderStatusRequest request) {
        return orderService.changeStatus(id, request.status());
    }

    @Operation(summary = "Supprimer une commande (en attente ou annulée uniquement)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        orderService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
