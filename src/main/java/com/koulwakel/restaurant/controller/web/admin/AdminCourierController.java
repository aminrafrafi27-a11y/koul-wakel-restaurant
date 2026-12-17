package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.CourierForm;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonResponse;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Livreurs : liste avec disponibilité, historique de chaque livreur. Le personnel change la disponibilité ;
 * l'administrateur crée, modifie et supprime (un livreur qui a déjà livré est conservé, on le passe inactif).
 */
@Controller
@RequestMapping("/admin/livreurs")
@RequiredArgsConstructor
public class AdminCourierController {

    private static final String LIST = "/admin/livreurs";

    private final DeliveryPersonService deliveryPersonService;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("couriers", deliveryPersonService.findAll());
        return "admin/couriers/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("courier", deliveryPersonService.findById(id));
        model.addAttribute("page", deliveryPersonService.findDeliveries(id,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE)));
        return "admin/couriers/detail";
    }

    @PostMapping("/{id}/disponibilite")
    public String availability(@PathVariable Long id, @RequestParam boolean available,
                               @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            DeliveryPersonResponse person = deliveryPersonService.updateAvailability(id, available);
            return person.fullName() + (person.available() ? " est disponible." : " est indisponible.");
        });
        return AdminSupport.back(back, LIST);
    }

    @GetMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String newCourier(Model model) {
        model.addAttribute("form", new CourierForm());
        model.addAttribute("courier", null);
        return "admin/couriers/form";
    }

    @PostMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("form") CourierForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        DeliveryPersonResponse[] saved = new DeliveryPersonResponse[1];
        if (AdminSupport.save(result, () -> saved[0] = deliveryPersonService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Livreur " + saved[0].fullName() + " ajouté.");
            return "redirect:" + LIST + "/" + saved[0].id();
        }
        model.addAttribute("courier", null);
        return "admin/couriers/form";
    }

    @GetMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String edit(@PathVariable Long id, Model model) {
        DeliveryPersonResponse courier = deliveryPersonService.findById(id);
        model.addAttribute("form", CourierForm.from(courier));
        model.addAttribute("courier", courier);
        return "admin/couriers/form";
    }

    @PostMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") CourierForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        DeliveryPersonResponse courier = deliveryPersonService.findById(id);
        if (AdminSupport.save(result, () -> deliveryPersonService.update(id, form.toRequest()))) {
            redirect.addFlashAttribute("success", "Fiche de " + form.getFirstName().trim() + " " + form.getLastName().trim()
                    + " enregistrée.");
            return "redirect:" + LIST + "/" + id;
        }
        model.addAttribute("courier", courier);
        return "admin/couriers/form";
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            String name = deliveryPersonService.findById(id).fullName();
            deliveryPersonService.delete(id);
            return "Livreur " + name + " supprimé.";
        });
        return "redirect:" + (deleted ? LIST : LIST + "/" + id);
    }
}
