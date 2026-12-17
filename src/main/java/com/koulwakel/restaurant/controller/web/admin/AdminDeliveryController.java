package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import com.koulwakel.restaurant.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Livraisons : suivi par statut et par livreur, affectation à un livreur disponible, départ, remise au client
 * ou échec (client absent, adresse introuvable).
 */
@Controller
@RequestMapping("/admin/livraisons")
@RequiredArgsConstructor
public class AdminDeliveryController {

    private static final String LIST = "/admin/livraisons";

    private final DeliveryService deliveryService;
    private final DeliveryPersonService deliveryPersonService;

    @GetMapping
    public String list(@RequestParam(required = false) DeliveryStatus statut,
                       @RequestParam(required = false) Long livreur,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", deliveryService.search(statut, livreur,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE)));
        model.addAttribute("statut", statut);
        model.addAttribute("livreur", livreur);
        model.addAttribute("couriers", deliveryPersonService.findAll());
        model.addAttribute("availableCouriers", deliveryPersonService.findAvailable());
        return "admin/deliveries/list";
    }

    @PostMapping("/{id}/affecter")
    public String assign(@PathVariable Long id, @RequestParam(required = false) Long deliveryPersonId,
                         @RequestParam(required = false) String back, RedirectAttributes redirect) {
        if (deliveryPersonId == null) {
            redirect.addFlashAttribute("error", "Choisissez un livreur.");
        } else {
            AdminSupport.attempt(redirect, () -> {
                DeliveryResponse delivery = deliveryService.assign(id, deliveryPersonId);
                return "Commande " + delivery.orderNumber() + " confiée à " + delivery.deliveryPersonName() + ".";
            });
        }
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/depart")
    public String start(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> "Commande " + deliveryService.start(id).orderNumber() + " partie en livraison.");
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/livree")
    public String complete(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> "Commande " + deliveryService.complete(id).orderNumber() + " livrée.");
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/echec")
    public String fail(@PathVariable Long id, @RequestParam(required = false) String reason,
                       @RequestParam(required = false) String back, RedirectAttributes redirect) {
        String cleanReason = AdminSupport.blankToNull(reason);
        if (cleanReason != null && cleanReason.length() > 200) {
            redirect.addFlashAttribute("error", "Le motif ne doit pas dépasser 200 caractères.");
            return AdminSupport.back(back, LIST);
        }
        AdminSupport.attempt(redirect, () -> "Livraison de la commande " + deliveryService.fail(id, cleanReason).orderNumber()
                + " déclarée en échec : la commande est annulée.");
        return AdminSupport.back(back, LIST);
    }
}
