package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.CustomerForm;
import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import com.koulwakel.restaurant.service.CustomerService;
import com.koulwakel.restaurant.service.OrderService;
import com.koulwakel.restaurant.service.ReservationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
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

/** Fichier clients : recherche, fiche avec historique des commandes et réservations, saisie et correction. */
@Controller
@RequestMapping("/admin/clients")
@RequiredArgsConstructor
public class AdminCustomerController {

    private static final String LIST = "/admin/clients";

    private final CustomerService customerService;
    private final OrderService orderService;
    private final ReservationService reservationService;

    @GetMapping
    public String list(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", customerService.search(q,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE, Sort.by("lastName", "firstName"))));
        model.addAttribute("q", q);
        return "admin/customers/list";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("customer", customerService.findById(id));
        model.addAttribute("orders", orderService.search(null, null, null, null, id, null,
                PageRequest.of(Math.max(page, 0), 10, Sort.by(Sort.Direction.DESC, "orderDate"))));
        model.addAttribute("reservations", reservationService.findForCustomer(id, PageRequest.of(0, 10)).content());
        return "admin/customers/detail";
    }

    @GetMapping("/nouveau")
    public String newCustomer(Model model) {
        model.addAttribute("form", new CustomerForm());
        model.addAttribute("customer", null);
        return "admin/customers/form";
    }

    @PostMapping("/nouveau")
    public String create(@Valid @ModelAttribute("form") CustomerForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        CustomerResponse[] saved = new CustomerResponse[1];
        if (AdminSupport.save(result, () -> saved[0] = customerService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Client " + saved[0].fullName() + " ajouté.");
            return "redirect:" + LIST + "/" + saved[0].id();
        }
        model.addAttribute("customer", null);
        return "admin/customers/form";
    }

    @GetMapping("/{id}/modifier")
    public String edit(@PathVariable Long id, Model model) {
        CustomerResponse customer = customerService.findById(id);
        model.addAttribute("form", CustomerForm.from(customer));
        model.addAttribute("customer", customer);
        return "admin/customers/form";
    }

    @PostMapping("/{id}/modifier")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") CustomerForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        CustomerResponse customer = customerService.findById(id);
        if (AdminSupport.save(result, () -> customerService.update(id, form.toRequest()))) {
            redirect.addFlashAttribute("success", "Fiche de " + form.getFirstName().trim() + " " + form.getLastName().trim()
                    + " enregistrée.");
            return "redirect:" + LIST + "/" + id;
        }
        model.addAttribute("customer", customer);
        return "admin/customers/form";
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            String name = customerService.findById(id).fullName();
            customerService.delete(id);
            return "Client " + name + " supprimé.";
        });
        return "redirect:" + (deleted ? LIST : LIST + "/" + id);
    }
}
