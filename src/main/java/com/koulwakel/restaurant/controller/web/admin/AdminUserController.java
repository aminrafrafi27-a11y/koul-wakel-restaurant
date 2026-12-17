package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.PasswordResetForm;
import com.koulwakel.restaurant.dto.admin.UserCreateForm;
import com.koulwakel.restaurant.dto.admin.UserForm;
import com.koulwakel.restaurant.dto.user.UserResponse;
import com.koulwakel.restaurant.entity.enums.RoleName;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.CustomerService;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import com.koulwakel.restaurant.service.UserAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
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
 * Comptes utilisateurs (administrateur) : recherche, création, rôles, activation, nouveau mot de passe, suppression.
 * Un administrateur ne peut ni se désactiver, ni se retirer le rôle, ni se supprimer.
 */
@Controller
@RequestMapping("/admin/utilisateurs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private static final String LIST = "/admin/utilisateurs";

    private final UserAdminService userAdminService;
    private final CustomerService customerService;
    private final DeliveryPersonService deliveryPersonService;

    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(required = false) RoleName role,
                       @RequestParam(required = false) Boolean actif, @RequestParam(defaultValue = "0") int page,
                       Model model) {
        model.addAttribute("page", userAdminService.search(q, role, actif,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE, Sort.by("username"))));
        model.addAttribute("q", q);
        model.addAttribute("role", role);
        model.addAttribute("actif", actif);
        return "admin/users/list";
    }

    @GetMapping("/nouveau")
    public String newUser(Model model) {
        UserCreateForm form = new UserCreateForm();
        form.getRoles().add(RoleName.STAFF);
        model.addAttribute("form", form);
        return form(model, null);
    }

    @PostMapping("/nouveau")
    public String create(@Valid @ModelAttribute("form") UserCreateForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        form.validate(result);
        UserResponse[] saved = new UserResponse[1];
        if (AdminSupport.save(result, () -> saved[0] = userAdminService.create(form.toCreateRequest()))) {
            redirect.addFlashAttribute("success", "Compte « " + saved[0].username() + " » créé.");
            return "redirect:" + LIST;
        }
        return form(model, null);
    }

    @GetMapping("/{id}/modifier")
    public String edit(@PathVariable Long id, Model model) {
        UserResponse user = userAdminService.findById(id);
        model.addAttribute("form", UserForm.from(user));
        return form(model, user);
    }

    @PostMapping("/{id}/modifier")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") UserForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails current, Model model, RedirectAttributes redirect) {
        UserResponse user = userAdminService.findById(id);
        form.validate(result);
        if (AdminSupport.save(result, () -> userAdminService.update(id, form.toUpdateRequest(), current.getId()))) {
            redirect.addFlashAttribute("success", "Compte « " + user.username() + " » enregistré.");
            return "redirect:" + LIST;
        }
        return form(model, user);
    }

    @PostMapping("/{id}/mot-de-passe")
    public String resetPassword(@PathVariable Long id, @Valid @ModelAttribute("passwordForm") PasswordResetForm passwordForm,
                                BindingResult result, Model model, RedirectAttributes redirect) {
        UserResponse user = userAdminService.findById(id);
        if (AdminSupport.save(result, () -> userAdminService.resetPassword(id, passwordForm.toRequest()))) {
            redirect.addFlashAttribute("success", "Nouveau mot de passe enregistré pour « " + user.username()
                    + " ». Communiquez-le à la personne concernée.");
            return "redirect:" + LIST + "/" + id + "/modifier";
        }
        model.addAttribute("form", UserForm.from(user));
        return form(model, user);
    }

    @PostMapping("/{id}/supprimer")
    public String delete(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails current,
                         RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            String username = userAdminService.findById(id).username();
            userAdminService.delete(id, current.getId());
            return "Compte « " + username + " » supprimé (la fiche client ou livreur et son historique sont conservés).";
        });
        return "redirect:" + (deleted ? LIST : LIST + "/" + id + "/modifier");
    }

    private String form(Model model, UserResponse user) {
        model.addAttribute("user", user);
        if (!model.containsAttribute("passwordForm")) {
            model.addAttribute("passwordForm", new PasswordResetForm());
        }
        model.addAttribute("allRoles", RoleName.values());
        model.addAttribute("customers", customerService.search(null,
                PageRequest.of(0, 1000, Sort.by("lastName", "firstName"))).content());
        model.addAttribute("couriers", deliveryPersonService.findAll());
        return "admin/users/form";
    }
}
