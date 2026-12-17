package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import com.koulwakel.restaurant.service.DeliveryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Espace livreur (rôle DELIVERY_PERSON) : uniquement les livraisons qui lui sont affectées. */
@Tag(name = "8. Espace livreur", description = "Livraisons affectées au livreur connecté (rôle DELIVERY_PERSON)")
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class CourierSpaceApiController {

    private final AccountService accountService;
    private final DeliveryService deliveryService;
    private final DeliveryPersonService deliveryPersonService;

    @Operation(summary = "Mes livraisons", description = "active=true : seulement les livraisons assignées ou en cours.")
    @GetMapping("/deliveries")
    public PageResponse<DeliveryResponse> myDeliveries(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                                       @RequestParam(defaultValue = "false") boolean active,
                                                       @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return deliveryService.findForCourier(courierId(user), active, pageable);
    }

    @Operation(summary = "Détail d'une de mes livraisons", description = "404 si elle est affectée à un autre livreur.")
    @GetMapping("/deliveries/{id}")
    public DeliveryResponse myDelivery(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                       @PathVariable Long id) {
        return deliveryService.findForCourier(id, courierId(user));
    }

    @Operation(summary = "Partir en livraison", description = "La commande doit être prête.")
    @PatchMapping("/deliveries/{id}/start")
    public DeliveryResponse start(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                  @PathVariable Long id) {
        return deliveryService.startForCourier(id, courierId(user));
    }

    @Operation(summary = "Confirmer la livraison", description = "La commande passe « Livrée », payée à la livraison.")
    @PatchMapping("/deliveries/{id}/complete")
    public DeliveryResponse complete(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                     @PathVariable Long id) {
        return deliveryService.completeForCourier(id, courierId(user));
    }

    @Operation(summary = "Signaler un échec de livraison", description = "Client absent, adresse introuvable...")
    @PatchMapping("/deliveries/{id}/fail")
    public DeliveryResponse fail(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                 @PathVariable Long id,
                                 @RequestParam(required = false) String reason) {
        return deliveryService.failForCourier(id, courierId(user), reason);
    }

    @Operation(summary = "Indiquer ma disponibilité", description = "Impossible de se déclarer disponible pendant une course.")
    @PatchMapping("/availability")
    public DeliveryPersonResponse availability(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                               @RequestParam boolean available) {
        return deliveryPersonService.updateAvailability(courierId(user), available);
    }

    private Long courierId(AppUserDetails user) {
        return accountService.requireDeliveryPersonId(user.getId());
    }
}
