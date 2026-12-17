package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonRequest;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "4. Livreurs")
@RestController
@RequestMapping("/api/delivery-persons")
@RequiredArgsConstructor
public class DeliveryPersonApiController {

    private final DeliveryPersonService deliveryPersonService;

    @Operation(summary = "Lister les livreurs")
    @GetMapping
    public List<DeliveryPersonResponse> findAll() {
        return deliveryPersonService.findAll();
    }

    @Operation(summary = "Livreurs disponibles (actifs et libres)")
    @GetMapping("/available")
    public List<DeliveryPersonResponse> available() {
        return deliveryPersonService.findAvailable();
    }

    @Operation(summary = "Consulter un livreur")
    @GetMapping("/{id}")
    public DeliveryPersonResponse findById(@PathVariable Long id) {
        return deliveryPersonService.findById(id);
    }

    @Operation(summary = "Historique des livraisons d'un livreur")
    @GetMapping("/{id}/deliveries")
    public PageResponse<DeliveryResponse> deliveries(@PathVariable Long id,
                                                     @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return deliveryPersonService.findDeliveries(id, pageable);
    }

    @Operation(summary = "Ajouter un livreur")
    @PostMapping
    public ResponseEntity<DeliveryPersonResponse> create(@Valid @RequestBody DeliveryPersonRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(deliveryPersonService.create(request));
    }

    @Operation(summary = "Modifier un livreur")
    @PutMapping("/{id}")
    public DeliveryPersonResponse update(@PathVariable Long id, @Valid @RequestBody DeliveryPersonRequest request) {
        return deliveryPersonService.update(id, request);
    }

    @Operation(summary = "Changer la disponibilité d'un livreur")
    @PatchMapping("/{id}/availability")
    public DeliveryPersonResponse updateAvailability(@PathVariable Long id, @RequestParam boolean available) {
        return deliveryPersonService.updateAvailability(id, available);
    }

    @Operation(summary = "Supprimer un livreur", description = "Refusé (409) si le livreur a un historique de livraisons.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        deliveryPersonService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
