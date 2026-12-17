package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.account.AccountResponse;
import com.koulwakel.restaurant.dto.account.ChangePasswordRequest;
import com.koulwakel.restaurant.dto.account.ProfileRequest;
import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import com.koulwakel.restaurant.entity.enums.RoleName;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * « Mon compte » (tout utilisateur connecté) : profil, changement de mot de passe et contenu propre au rôle,
 * toujours limité aux données de l'utilisateur (ses commandes, ses réservations, ses livraisons).
 */
@Controller
@RequestMapping("/compte")
@RequiredArgsConstructor
public class AccountController {

    private static final int LAST_ITEMS = 5;

    private final AccountService accountService;
    private final OrderService orderService;
    private final ReservationService reservationService;
    private final DeliveryService deliveryService;
    private final DeliveryPersonService deliveryPersonService;
    private final StatisticsService statisticsService;

    @GetMapping
    public String account(@AuthenticationPrincipal AppUserDetails user, Model model) {
        if (!model.containsAttribute("passwordForm")) {
            model.addAttribute("passwordForm", new ChangePasswordRequest());
        }
        populate(user, model);
        return "account/account";
    }

    @PostMapping("/mot-de-passe")
    public String changePassword(@AuthenticationPrincipal AppUserDetails user,
                                 @Valid @ModelAttribute("passwordForm") ChangePasswordRequest form,
                                 BindingResult result, Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                accountService.changePassword(user.getId(), form);
                redirect.addFlashAttribute("success", "Votre mot de passe a été modifié.");
                return "redirect:/compte";
            } catch (InvalidRequestException e) {
                result.reject("password", e.getMessage());
            }
        }
        populate(user, model);
        return "account/account";
    }

    /** Coordonnées du client (pré-remplissage des commandes et réservations). */
    @PostMapping("/profil")
    public String updateProfile(@AuthenticationPrincipal AppUserDetails user,
                                @Valid @ModelAttribute("profileForm") ProfileRequest form,
                                BindingResult result, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            if (!model.containsAttribute("passwordForm")) {
                model.addAttribute("passwordForm", new ChangePasswordRequest());
            }
            populate(user, model);
            return "account/account";
        }
        accountService.updateProfile(user.getId(), form);
        redirect.addFlashAttribute("success", "Vos coordonnées ont été mises à jour.");
        return "redirect:/compte";
    }

    /** Les rôles affichés sont relus en base (ils ont pu changer depuis la connexion). */
    private void populate(AppUserDetails user, Model model) {
        AccountResponse account = accountService.me(user.getId());
        boolean isAdmin = account.roles().contains(RoleName.ADMIN);
        boolean isStaff = isAdmin || account.roles().contains(RoleName.STAFF);
        boolean isCustomer = account.roles().contains(RoleName.CUSTOMER);
        boolean isCourier = account.roles().contains(RoleName.DELIVERY_PERSON);
        model.addAttribute("account", account);
        model.addAttribute("isAdmin", isAdmin);
        model.addAttribute("isStaff", isStaff);
        model.addAttribute("isCustomer", isCustomer);
        model.addAttribute("isCourier", isCourier);

        PageRequest last = PageRequest.of(0, LAST_ITEMS);
        if (isCustomer && account.customerId() != null) {
            if (!model.containsAttribute("profileForm")) {
                CustomerResponse profile = accountService.customerProfile(user.getId());
                ProfileRequest profileForm = new ProfileRequest();
                profileForm.setFirstName(profile.firstName());
                profileForm.setLastName(profile.lastName());
                profileForm.setPhone(profile.phone());
                profileForm.setAddress(profile.address());
                model.addAttribute("profileForm", profileForm);
            }
            model.addAttribute("orders", orderService.findForCustomer(account.customerId(), last).content());
            model.addAttribute("reservations", reservationService.findForCustomer(account.customerId(), last).content());
        }
        if (isCourier && account.deliveryPersonId() != null) {
            model.addAttribute("courier", deliveryPersonService.findById(account.deliveryPersonId()));
            model.addAttribute("activeDeliveries",
                    deliveryService.findForCourier(account.deliveryPersonId(), true, PageRequest.of(0, 20)).content());
            model.addAttribute("recentDeliveries",
                    deliveryService.findForCourier(account.deliveryPersonId(), false, last).content());
        }
        if (isStaff) {
            model.addAttribute("dashboard", statisticsService.dashboard());
        }
    }
}
