package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import com.koulwakel.restaurant.dto.table.ReservationForm;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.service.CustomerService;
import com.koulwakel.restaurant.service.DiningTableService;
import com.koulwakel.restaurant.service.ReservationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;

/** Réservations : liste filtrée (à venir par défaut), confirmation, annulation, fin de service, saisie et modification. */
@Controller
@RequestMapping("/admin/reservations")
@RequiredArgsConstructor
public class AdminReservationController {

    private static final String LIST = "/admin/reservations";

    private final ReservationService reservationService;
    private final DiningTableService tableService;
    private final CustomerService customerService;

    /** Sans paramètre « du », la liste commence à aujourd'hui ; « du » vide affiche toutes les dates. */
    @GetMapping
    public String list(@RequestParam(required = false) ReservationStatus statut,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                       @RequestParam(required = false) Long table,
                       @RequestParam(required = false) String q,
                       @RequestParam(defaultValue = "0") int page,
                       HttpServletRequest request, Model model) {
        LocalDate from = request.getParameterMap().containsKey("du") ? du : LocalDate.now();
        model.addAttribute("page", reservationService.search(statut, from, au, table, q,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE,
                        Sort.by("reservationDate", "reservationTime"))));
        model.addAttribute("statut", statut);
        model.addAttribute("du", from);
        model.addAttribute("au", au);
        model.addAttribute("table", table);
        model.addAttribute("q", q);
        model.addAttribute("tables", tableService.findAll(null));
        model.addAttribute("today", LocalDate.now());
        return "admin/reservations/list";
    }

    @PostMapping("/{id}/confirmer")
    public String confirm(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> "Réservation " + reservationService.confirm(id).reference() + " confirmée.");
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/annuler")
    public String cancel(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> "Réservation " + reservationService.cancel(id).reference() + " annulée.");
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/terminer")
    public String complete(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> "Réservation " + reservationService.complete(id).reference() + " terminée.");
        return AdminSupport.back(back, LIST);
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            String reference = reservationService.findById(id).reference();
            reservationService.delete(id);
            return "Réservation " + reference + " supprimée.";
        });
        return AdminSupport.back(back, LIST);
    }

    // ----------------------------------------------------------------- Saisie / modification

    /** Avec « client », le formulaire reprend les coordonnées de sa fiche (raccourci depuis la fiche client). */
    @GetMapping("/nouvelle")
    public String newReservation(@RequestParam(required = false) Long client, Model model) {
        ReservationForm form = new ReservationForm();
        form.setDate(LocalDate.now());
        if (client != null) {
            CustomerResponse customer = customerService.findById(client);
            form.setFirstName(customer.firstName());
            form.setLastName(customer.lastName());
            form.setPhone(customer.phone());
            form.setEmail(customer.email());
        }
        model.addAttribute("form", form);
        return form(model, null);
    }

    @PostMapping("/nouvelle")
    public String create(@Valid @ModelAttribute("form") ReservationForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        ReservationResponse[] saved = new ReservationResponse[1];
        if (AdminSupport.save(result, () -> saved[0] = reservationService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Réservation " + saved[0].reference() + " enregistrée : table n°"
                    + saved[0].tableNumber() + ", " + AdminSupport.plural(saved[0].partySize(), "personne", "personnes") + ".");
            return "redirect:" + LIST + "?du=" + saved[0].date();
        }
        return form(model, null);
    }

    @GetMapping("/{id}/modifier")
    public String edit(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        ReservationResponse reservation = reservationService.findById(id);
        if (!ReservationService.ACTIVE_STATUSES.contains(reservation.status())) {
            redirect.addFlashAttribute("error", "La réservation " + reservation.reference() + " est « "
                    + reservation.statusLabel().toLowerCase() + " » : elle ne peut plus être modifiée.");
            return "redirect:" + LIST + "?du=";
        }
        ReservationForm form = new ReservationForm();
        String[] names = splitName(reservation.customerName());
        form.setFirstName(names[0]);
        form.setLastName(names[1]);
        form.setPhone(reservation.customerPhone());
        form.setEmail(reservation.customerEmail());
        form.setDate(reservation.date());
        form.setTime(reservation.time());
        form.setPartySize(reservation.partySize());
        form.setComment(reservation.comment());
        form.setTableId(reservation.tableId());
        model.addAttribute("form", form);
        return form(model, reservation);
    }

    @PostMapping("/{id}/modifier")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") ReservationForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        ReservationResponse reservation = reservationService.findById(id);
        ReservationResponse[] saved = new ReservationResponse[1];
        if (AdminSupport.save(result, () -> saved[0] = reservationService.update(id, form.toRequest()))) {
            redirect.addFlashAttribute("success", "Réservation " + saved[0].reference() + " modifiée.");
            return "redirect:" + LIST + "?du=" + saved[0].date();
        }
        return form(model, reservation);
    }

    private String form(Model model, ReservationResponse reservation) {
        model.addAttribute("reservation", reservation);
        model.addAttribute("timeSlots", reservationService.timeSlots());
        model.addAttribute("tables", tableService.findAll(null).stream()
                .filter(t -> t.status() != TableStatus.HORS_SERVICE).toList());
        return "admin/reservations/form";
    }

    /** « Prénom Nom » du client : le premier mot est le prénom, le reste le nom. */
    private static String[] splitName(String fullName) {
        String name = fullName == null ? "" : fullName.trim();
        int space = name.indexOf(' ');
        return space < 0 ? new String[]{name, ""} : new String[]{name.substring(0, space), name.substring(space + 1)};
    }
}
