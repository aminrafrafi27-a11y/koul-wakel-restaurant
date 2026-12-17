package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.contact.ContactMessageRequest;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.CartService;
import com.koulwakel.restaurant.service.CategoryService;
import com.koulwakel.restaurant.service.ContactMessageService;
import com.koulwakel.restaurant.service.ReservationService;
import com.koulwakel.restaurant.service.SiteService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Pages d'information : livraison, à propos et contact (le formulaire enregistre le message en base). */
@Controller
@RequiredArgsConstructor
public class InfoController {

    private final CartService cartService;
    private final CategoryService categoryService;
    private final SiteService siteService;
    private final ReservationService reservationService;
    private final ContactMessageService contactMessageService;

    @GetMapping("/livraison")
    public String delivery(Model model) {
        model.addAttribute("deliveryFee", cartService.getDeliveryFee());
        model.addAttribute("categories", categoryService.findAll());
        return "public/delivery";
    }

    @GetMapping("/a-propos")
    public String about(Model model) {
        model.addAttribute("figures", siteService.figures());
        model.addAttribute("categories", categoryService.findAll());
        return "public/about";
    }

    @GetMapping("/contact")
    public String contact(@AuthenticationPrincipal AppUserDetails user, Model model) {
        if (!model.containsAttribute("contactForm")) {
            ContactMessageRequest form = new ContactMessageRequest();
            if (user != null) {
                form.setFullName(user.getFullName());
                form.setEmail(user.getEmail());
            }
            model.addAttribute("contactForm", form);
        }
        populateContact(model);
        return "public/contact";
    }

    @PostMapping("/contact")
    public String send(@Valid @ModelAttribute("contactForm") ContactMessageRequest form, BindingResult result,
                       Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            populateContact(model);
            return "public/contact";
        }
        contactMessageService.create(form);
        String firstName = form.getFullName().trim().split("\\s+")[0];
        redirect.addFlashAttribute("success", "Merci " + firstName + ", votre message a bien été envoyé. "
                + "Nous vous répondrons à " + form.getEmail().trim() + ".");
        return "redirect:/contact";
    }

    private void populateContact(Model model) {
        model.addAttribute("subjects", ContactMessageService.SUBJECTS);
        model.addAttribute("openingTime", reservationService.getOpeningTime());
        model.addAttribute("lastSlot", reservationService.getLastSlot());
    }
}
