package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.service.ContactMessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Messages reçus par le formulaire de contact : à traiter d'abord, marqués traités une fois la réponse faite. */
@Controller
@RequestMapping("/admin/messages")
@RequiredArgsConstructor
public class AdminMessageController {

    private static final String LIST = "/admin/messages";

    private final ContactMessageService contactMessageService;

    /** Onglets : {@code a-traiter} (par défaut), {@code traites} ou {@code tous}. */
    @GetMapping
    public String list(@RequestParam(defaultValue = "a-traiter") String filtre, @RequestParam(defaultValue = "0") int page,
                       Model model) {
        Boolean handled = switch (filtre) {
            case "traites" -> Boolean.TRUE;
            case "tous" -> null;
            default -> Boolean.FALSE;
        };
        model.addAttribute("page", contactMessageService.search(handled,
                PageRequest.of(Math.max(page, 0), 10, Sort.by(Sort.Direction.DESC, "createdAt"))));
        model.addAttribute("filtre", handled == null ? "tous" : handled ? "traites" : "a-traiter");
        model.addAttribute("total", contactMessageService.search(null, PageRequest.of(0, 1)).totalElements());
        return "admin/messages/list";
    }

    @PostMapping("/{id}/traite")
    public String markHandled(@PathVariable Long id, @RequestParam boolean handled,
                              @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            var message = contactMessageService.markHandled(id, handled);
            return "Message de " + message.fullName() + (handled ? " marqué comme traité." : " remis à traiter.");
        });
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            String name = contactMessageService.findById(id).fullName();
            contactMessageService.delete(id);
            return "Message de " + name + " supprimé.";
        });
        return AdminSupport.back(back, LIST);
    }
}
