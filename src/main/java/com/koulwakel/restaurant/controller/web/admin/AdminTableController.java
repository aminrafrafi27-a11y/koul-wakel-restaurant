package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.TableForm;
import com.koulwakel.restaurant.dto.table.DiningTableResponse;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.service.DiningTableService;
import com.koulwakel.restaurant.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
import java.time.LocalTime;
import java.util.List;

/**
 * Tables de la salle : état en direct (le personnel libère ou met hors service), recherche des tables libres pour
 * un créneau, création / modification / suppression réservées à l'administrateur.
 */
@Controller
@RequestMapping("/admin/tables")
@RequiredArgsConstructor
public class AdminTableController {

    private static final String LIST = "/admin/tables";

    private final DiningTableService tableService;
    private final ReservationService reservationService;

    @GetMapping
    public String list(@RequestParam(required = false) TableStatus etat,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                       @RequestParam(required = false) @DateTimeFormat(pattern = "HH:mm") LocalTime heure,
                       @RequestParam(required = false) Integer personnes,
                       Model model) {
        List<DiningTableResponse> all = tableService.findAll(null);
        model.addAttribute("tables", etat == null ? all : all.stream().filter(t -> t.status() == etat).toList());
        model.addAttribute("etat", etat);
        model.addAttribute("counts", java.util.Arrays.stream(TableStatus.values())
                .collect(java.util.stream.Collectors.toMap(s -> s, s -> all.stream().filter(t -> t.status() == s).count())));
        model.addAttribute("seats", all.stream().filter(t -> t.status() != TableStatus.HORS_SERVICE)
                .mapToInt(DiningTableResponse::capacity).sum());
        model.addAttribute("timeSlots", reservationService.timeSlots());
        model.addAttribute("date", date != null ? date : LocalDate.now());
        model.addAttribute("heure", heure);
        model.addAttribute("personnes", personnes != null ? personnes : 2);
        if (date != null && heure != null && personnes != null) {
            try {
                model.addAttribute("freeTables", reservationService.findAvailableTables(date, heure, personnes));
            } catch (RuntimeException e) {
                model.addAttribute("availabilityError", e.getMessage());
            }
        }
        return "admin/tables/list";
    }

    /** Le personnel change l'état d'une table (libérée après le départ des clients, hors service...). */
    @PostMapping("/{id}/etat")
    public String changeStatus(@PathVariable Long id, @RequestParam TableStatus status,
                               @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            DiningTableResponse table = tableService.updateStatus(id, status);
            return "Table n°" + table.number() + " : " + table.statusLabel().toLowerCase() + ".";
        });
        return AdminSupport.back(back, LIST);
    }

    @GetMapping("/nouvelle")
    @PreAuthorize("hasRole('ADMIN')")
    public String newTable(Model model) {
        model.addAttribute("form", new TableForm());
        model.addAttribute("table", null);
        return "admin/tables/form";
    }

    @PostMapping("/nouvelle")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("form") TableForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        if (AdminSupport.save(result, () -> tableService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Table n°" + form.getNumber() + " ajoutée.");
            return "redirect:" + LIST;
        }
        model.addAttribute("table", null);
        return "admin/tables/form";
    }

    @GetMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String edit(@PathVariable Long id, Model model) {
        DiningTableResponse table = tableService.findById(id);
        model.addAttribute("form", TableForm.from(table));
        model.addAttribute("table", table);
        return "admin/tables/form";
    }

    @PostMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") TableForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        DiningTableResponse table = tableService.findById(id);
        if (AdminSupport.save(result, () -> tableService.update(id, form.toRequest()))) {
            redirect.addFlashAttribute("success", "Table n°" + form.getNumber() + " modifiée.");
            return "redirect:" + LIST;
        }
        model.addAttribute("table", table);
        return "admin/tables/form";
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            int number = tableService.findById(id).number();
            tableService.delete(id);
            return "Table n°" + number + " supprimée.";
        });
        return "redirect:" + LIST;
    }
}
