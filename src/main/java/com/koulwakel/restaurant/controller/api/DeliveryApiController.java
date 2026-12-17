package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.delivery.AssignDeliveryRequest;
import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.dto.order.DeliveryInfoRequest;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.service.DeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.*;

@Tag(name = "4. Livraisons")
@RestController
@RequestMapping("/api/deliveries")
@RequiredArgsConstructor
public class DeliveryApiController {

    private final DeliveryService deliveryService;

    @Operation(summary = "Lister les livraisons (filtres : statut, livreur)")
    @GetMapping
    public PageResponse<DeliveryResponse> search(@RequestParam(required = false) DeliveryStatus status,
                                                 @RequestParam(required = false) Long deliveryPersonId,
                                                 @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return deliveryService.search(status, deliveryPersonId, pageable);
    }

    @Operation(summary = "Consulter une livraison")
    @GetMapping("/{id}")
    public DeliveryResponse findById(@PathVariable Long id) {
        return deliveryService.findById(id);
    }

    @Operation(summary = "Modifier l'adresse, le téléphone ou les instructions (avant le départ)")
    @PutMapping("/{id}")
    public DeliveryResponse updateInfo(@PathVariable Long id, @Valid @RequestBody DeliveryInfoRequest request) {
        return deliveryService.updateInfo(id, request);
    }

    @Operation(summary = "Affecter un livreur", description = "Refusé (409) si le livreur est indisponible ou inactif.")
    @PutMapping("/{id}/assign")
    public DeliveryResponse assign(@PathVariable Long id, @Valid @RequestBody AssignDeliveryRequest request) {
        return deliveryService.assign(id, request.deliveryPersonId());
    }

    @Operation(summary = "Départ en livraison (la commande doit être prête)")
    @PatchMapping("/{id}/start")
    public DeliveryResponse start(@PathVariable Long id) {
        return deliveryService.start(id);
    }

    @Operation(summary = "Confirmer la livraison au client")
    @PatchMapping("/{id}/complete")
    public DeliveryResponse complete(@PathVariable Long id) {
        return deliveryService.complete(id);
    }

    @Operation(summary = "Déclarer un échec de livraison (la commande est annulée)")
    @PatchMapping("/{id}/fail")
    public DeliveryResponse fail(@PathVariable Long id, @RequestParam(required = false) String reason) {
        return deliveryService.fail(id, reason);
    }
}
