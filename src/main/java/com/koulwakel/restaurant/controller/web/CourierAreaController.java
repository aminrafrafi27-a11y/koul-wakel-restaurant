package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import com.koulwakel.restaurant.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.function.Supplier;

/**
 * Boutons de l'espace livreur (page « Mon compte ») : départ, livraison effectuée, échec et disponibilité.
 * Le livreur n'agit que sur les livraisons qui lui sont affectées ; les règles sont celles du service
 * (départ seulement quand la commande est prête, etc.). Chaque action revient sur « Mon compte » avec un message.
 */
@Controller
@RequestMapping("/livreur")
@RequiredArgsConstructor
public class CourierAreaController {

    private static final String BACK = "redirect:/compte";

    private final AccountService accountService;
    private final DeliveryService deliveryService;
    private final DeliveryPersonService deliveryPersonService;

    @PostMapping("/livraisons/{id}/depart")
    public String start(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id, RedirectAttributes redirect) {
        attempt(redirect, () -> {
            DeliveryResponse delivery = deliveryService.startForCourier(id, courierId(user));
            return "Départ enregistré pour la commande " + delivery.orderNumber() + ".";
        });
        return BACK;
    }

    @PostMapping("/livraisons/{id}/livree")
    public String complete(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id, RedirectAttributes redirect) {
        attempt(redirect, () -> {
            DeliveryResponse delivery = deliveryService.completeForCourier(id, courierId(user));
            return "La commande " + delivery.orderNumber() + " est livrée.";
        });
        return BACK;
    }

    @PostMapping("/livraisons/{id}/echec")
    public String fail(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                       @RequestParam(required = false) String reason, RedirectAttributes redirect) {
        String cleanReason = reason == null || reason.isBlank() ? null : reason.trim();
        attempt(redirect, () -> {
            DeliveryResponse delivery = deliveryService.failForCourier(id, courierId(user), cleanReason);
            return "Échec enregistré pour la commande " + delivery.orderNumber() + ". Le restaurant est prévenu.";
        });
        return BACK;
    }

    @PostMapping("/disponibilite")
    public String availability(@AuthenticationPrincipal AppUserDetails user, @RequestParam boolean available,
                               RedirectAttributes redirect) {
        attempt(redirect, () -> {
            deliveryPersonService.updateAvailability(courierId(user), available);
            return available ? "Vous êtes disponible pour de nouvelles livraisons." : "Vous êtes indiqué comme indisponible.";
        });
        return BACK;
    }

    private Long courierId(AppUserDetails user) {
        return accountService.requireDeliveryPersonId(user.getId());
    }

    /** Une règle non respectée (commande pas encore prête, livraison d'un autre livreur...) devient un message. */
    private static void attempt(RedirectAttributes redirect, Supplier<String> action) {
        try {
            redirect.addFlashAttribute("success", action.get());
        } catch (BusinessException | ResourceNotFoundException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
    }
}
