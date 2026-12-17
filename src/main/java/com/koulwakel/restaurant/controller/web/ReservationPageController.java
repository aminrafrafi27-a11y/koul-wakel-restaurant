package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import com.koulwakel.restaurant.dto.table.ReservationForm;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.enums.RoleName;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import com.koulwakel.restaurant.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Réservation de table en ligne : vérification des disponibilités, choix d'une table (ou attribution
 * automatique), confirmation, puis suivi et annulation par référence + email.
 */
@Controller
@RequestMapping("/reservation")
@RequiredArgsConstructor
public class ReservationPageController {

    private final ReservationService reservationService;
    private final AccountService accountService;

    /** Formulaire ; avec date, heure et nombre de personnes, affiche aussi les tables disponibles. */
    @GetMapping
    public String form(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime time,
                       @RequestParam(name = "personnes", required = false) Integer partySize,
                       @AuthenticationPrincipal AppUserDetails user, Model model) {
        ReservationForm form = new ReservationForm();
        form.setDate(date);
        form.setTime(time);
        if (partySize != null) {
            form.setPartySize(partySize);
        }
        prefill(form, user);
        model.addAttribute("form", form);
        populate(model, form, user, date != null && time != null && partySize != null);
        return "public/reservation";
    }

    @PostMapping
    public String book(@Valid @ModelAttribute("form") ReservationForm form, BindingResult result,
                       @AuthenticationPrincipal AppUserDetails user, Model model, RedirectAttributes redirect) {
        if (isCustomer(user)) {
            prefill(form, user);
        }
        if (!result.hasErrors()) {
            try {
                ReservationResponse reservation = isCustomer(user)
                        ? reservationService.createForCustomer(accountService.requireCustomerId(user.getId()),
                        form.toCustomerRequest())
                        : reservationService.create(form.toRequest());
                redirect.addFlashAttribute("reservation", reservation);
                return "redirect:/reservation/confirmation";
            } catch (BusinessException | InvalidRequestException | ResourceNotFoundException e) {
                result.reject("reservation", e.getMessage());
            }
        }
        populate(model, form, user, form.getDate() != null && form.getTime() != null && form.getPartySize() != null);
        return "public/reservation";
    }

    /** Récapitulatif après enregistrement (données transmises par la redirection). */
    @GetMapping("/confirmation")
    public String confirmation(Model model) {
        if (!model.containsAttribute("reservation")) {
            return "redirect:/reservation";
        }
        model.addAttribute("cancelMinHours", reservationService.getCancelMinHours());
        return "public/reservation-confirmation";
    }

    // ------------------------------------------------------------ Suivi par référence + email

    /** Affiche aussi la réservation après une annulation (référence et email transmis en attributs flash). */
    @GetMapping("/suivi")
    public String trackingForm(Model model) {
        if (model.getAttribute("reference") instanceof String reference
                && model.getAttribute("email") instanceof String email && !reference.isBlank()) {
            try {
                show(model, reservationService.findByReference(reference.trim(), email.trim()));
            } catch (ResourceNotFoundException ignored) {
                // référence ou email incorrect : seul le message d'erreur est affiché
            }
        }
        return "public/reservation-tracking";
    }

    @PostMapping("/suivi")
    public String track(@RequestParam String reference, @RequestParam String email, Model model) {
        model.addAttribute("reference", reference);
        model.addAttribute("email", email);
        if (reference.isBlank() || email.isBlank()) {
            model.addAttribute("error", "Indiquez la référence de la réservation et l'email utilisé.");
            return "public/reservation-tracking";
        }
        try {
            show(model, reservationService.findByReference(reference.trim(), email.trim()));
        } catch (ResourceNotFoundException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "public/reservation-tracking";
    }

    /** Redirection après l'envoi : recharger la page ne renvoie pas le formulaire d'annulation. */
    @PostMapping("/suivi/annuler")
    public String cancel(@RequestParam String reference, @RequestParam String email, RedirectAttributes redirect) {
        redirect.addFlashAttribute("reference", reference);
        redirect.addFlashAttribute("email", email);
        try {
            reservationService.cancelByCustomer(reference.trim(), email.trim());
            redirect.addFlashAttribute("success", "Votre réservation est annulée.");
        } catch (BusinessException | ResourceNotFoundException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/reservation/suivi";
    }

    // ------------------------------------------------------------ Outils

    private void show(Model model, ReservationResponse reservation) {
        model.addAttribute("reservation", reservation);
        model.addAttribute("canCancel", reservationService.canCancelOnline(reservation));
        model.addAttribute("cancelMinHours", reservationService.getCancelMinHours());
    }

    private void populate(Model model, ReservationForm form, AppUserDetails user, boolean checkAvailability) {
        model.addAttribute("timeSlots", reservationService.timeSlots());
        model.addAttribute("openingTime", reservationService.getOpeningTime());
        model.addAttribute("lastSlot", reservationService.getLastSlot());
        model.addAttribute("cancelMinHours", reservationService.getCancelMinHours());
        model.addAttribute("today", LocalDate.now());
        model.addAttribute("isCustomer", isCustomer(user));
        if (checkAvailability) {
            try {
                model.addAttribute("availableTables",
                        reservationService.findAvailableTables(form.getDate(), form.getTime(), form.getPartySize()));
            } catch (BusinessException | InvalidRequestException e) {
                model.addAttribute("availabilityError", e.getMessage());
            }
        }
    }

    /** Client connecté : ses coordonnées viennent de sa fiche (non modifiables ici). */
    private void prefill(ReservationForm form, AppUserDetails user) {
        if (isCustomer(user)) {
            CustomerResponse profile = accountService.customerProfile(user.getId());
            form.setFirstName(profile.firstName());
            form.setLastName(profile.lastName());
            form.setPhone(profile.phone());
            form.setEmail(profile.email());
        }
    }

    private static boolean isCustomer(AppUserDetails user) {
        return user != null && user.hasRole(RoleName.CUSTOMER);
    }
}
