package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.OrderForm;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.service.CartService;
import com.koulwakel.restaurant.service.CustomerService;
import com.koulwakel.restaurant.service.DeliveryPersonService;
import com.koulwakel.restaurant.service.DeliveryService;
import com.koulwakel.restaurant.service.DiningTableService;
import com.koulwakel.restaurant.service.DishService;
import com.koulwakel.restaurant.service.OrderService;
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
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Map;

/**
 * Commandes : file des commandes en cours (rafraîchie automatiquement), historique filtré, fiche détaillée,
 * changement de statut, affectation d'un livreur, saisie d'une commande par le personnel.
 */
@Controller
@RequestMapping("/admin/commandes")
@RequiredArgsConstructor
public class AdminOrderController {

    private static final String LIST = "/admin/commandes";

    private final OrderService orderService;
    private final DeliveryService deliveryService;
    private final DeliveryPersonService deliveryPersonService;
    private final DiningTableService tableService;
    private final DishService dishService;
    private final CustomerService customerService;
    private final CartService cartService;

    /** File des commandes en cours, de la plus ancienne à la plus récente (ordre de préparation). */
    @GetMapping
    public String active(Model model) {
        model.addAttribute("orders", orderService.findActive());
        model.addAttribute("signature", orderService.activeSignature());
        model.addAttribute("view", "en-cours");
        return "admin/orders/list";
    }

    /** Historique complet avec recherche (numéro, client, téléphone) et filtres. */
    @GetMapping("/historique")
    public String history(@RequestParam(required = false) OrderStatus statut,
                          @RequestParam(required = false) OrderType type,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                          @RequestParam(required = false) String q,
                          @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", orderService.search(statut, type, du, au, null, q,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE, Sort.by(Sort.Direction.DESC, "orderDate"))));
        model.addAttribute("statut", statut);
        model.addAttribute("type", type);
        model.addAttribute("du", du);
        model.addAttribute("au", au);
        model.addAttribute("q", q);
        model.addAttribute("view", "historique");
        return "admin/orders/list";
    }

    /** Empreinte des commandes en cours : la page se recharge seulement si elle a changé. */
    @GetMapping("/etat")
    @ResponseBody
    public Map<String, String> state() {
        return Map.of("signature", orderService.activeSignature());
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        OrderResponse order = orderService.findById(id);
        model.addAttribute("order", order);
        model.addAttribute("steps", OrderStatus.progressFor(order.type()));
        if (order.delivery() != null) {
            model.addAttribute("couriers", deliveryPersonService.findAvailable());
        }
        return "admin/orders/detail";
    }

    @PostMapping("/{id}/statut")
    public String changeStatus(@PathVariable Long id, @RequestParam OrderStatus status,
                               @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            OrderResponse order = orderService.changeStatus(id, status);
            return "Commande " + order.orderNumber() + " : " + order.statusLabel().toLowerCase() + ".";
        });
        return AdminSupport.back(back, LIST + "/" + id);
    }

    /** Affecte (ou change) le livreur d'une commande en livraison. */
    @PostMapping("/{id}/livreur")
    public String assignCourier(@PathVariable Long id, @RequestParam(required = false) Long deliveryPersonId,
                                RedirectAttributes redirect) {
        if (deliveryPersonId == null) {
            redirect.addFlashAttribute("error", "Choisissez un livreur.");
            return "redirect:" + LIST + "/" + id;
        }
        AdminSupport.attempt(redirect, () -> {
            OrderResponse order = orderService.findById(id);
            if (order.delivery() == null) {
                throw new BusinessException("Cette commande n'est pas une livraison.");
            }
            var delivery = deliveryService.assign(order.delivery().id(), deliveryPersonId);
            return "Livraison de la commande " + order.orderNumber() + " confiée à " + delivery.deliveryPersonName() + ".";
        });
        return "redirect:" + LIST + "/" + id;
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            String number = orderService.findById(id).orderNumber();
            orderService.delete(id);
            return "Commande " + number + " supprimée.";
        });
        return "redirect:" + (deleted ? LIST + "/historique" : LIST + "/" + id);
    }

    // ----------------------------------------------------------------- Saisie par le personnel

    @GetMapping("/nouvelle")
    public String newOrder(@RequestParam(required = false) Long client, Model model) {
        OrderForm form = new OrderForm();
        form.setCustomerId(client);
        model.addAttribute("form", form.withEmptyLines());
        populateForm(model);
        return "admin/orders/form";
    }

    @PostMapping("/nouvelle")
    public String createOrder(@Valid @ModelAttribute("form") OrderForm form, BindingResult result, Model model,
                              RedirectAttributes redirect) {
        form.validate(result);
        OrderResponse[] created = new OrderResponse[1];
        if (AdminSupport.save(result, () -> created[0] = orderService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Commande " + created[0].orderNumber() + " enregistrée ("
                    + created[0].typeLabel().toLowerCase() + ").");
            return "redirect:" + LIST + "/" + created[0].id();
        }
        form.withEmptyLines();
        populateForm(model);
        return "admin/orders/form";
    }

    private void populateForm(Model model) {
        model.addAttribute("deliveryFee", cartService.getDeliveryFee());
        model.addAttribute("dishes", dishService.search(null, null, true, null, null,
                PageRequest.of(0, 500, Sort.by("category.displayOrder", "category.name", "name"))).content());
        model.addAttribute("tables", tableService.findAll(null).stream()
                .filter(t -> t.status() != TableStatus.HORS_SERVICE).toList());
        model.addAttribute("customers", customerService.search(null,
                PageRequest.of(0, 1000, Sort.by("lastName", "firstName"))).content());
    }
}
