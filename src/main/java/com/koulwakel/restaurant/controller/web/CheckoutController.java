package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.cart.Cart;
import com.koulwakel.restaurant.dto.cart.CartView;
import com.koulwakel.restaurant.dto.cart.CheckoutForm;
import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import com.koulwakel.restaurant.service.CartService;
import com.koulwakel.restaurant.service.OrderService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
 * Validation de commande (comptes clients) : type de commande, table ou adresse de livraison, remarques.
 * Le paiement est simulé (sur place ou à la livraison) : aucune passerelle bancaire.
 */
@Controller
@RequestMapping("/commande")
@RequiredArgsConstructor
public class CheckoutController {

    private final CartService cartService;
    private final AccountService accountService;
    private final OrderService orderService;

    @GetMapping
    public String checkout(@AuthenticationPrincipal AppUserDetails user, HttpSession session, Model model,
                           RedirectAttributes redirect) {
        CartView cart = cartService.view(SessionCart.of(session));
        if (cart.isEmpty()) {
            redirect.addFlashAttribute("error", "Votre panier est vide : choisissez vos plats avant de commander.");
            return "redirect:/menu";
        }
        CustomerResponse profile = accountService.customerProfile(user.getId());
        CheckoutForm form = new CheckoutForm();
        form.setType(OrderType.LIVRAISON);
        form.setContactName(profile.fullName());
        form.setContactPhone(profile.phone());
        form.setAddress(profile.address());
        model.addAttribute("form", form);
        populate(model, profile, cart);
        return "public/checkout";
    }

    @PostMapping
    public String placeOrder(@AuthenticationPrincipal AppUserDetails user,
                             @Valid @ModelAttribute("form") CheckoutForm form, BindingResult result,
                             HttpSession session, Model model, RedirectAttributes redirect) {
        Cart cart = SessionCart.of(session);
        CustomerResponse profile = accountService.customerProfile(user.getId());
        if (!result.hasErrors()) {
            try {
                OrderResponse order = cartService.checkout(cart, profile.id(), form);
                redirect.addFlashAttribute("success", "Votre commande " + order.orderNumber()
                        + " est enregistrée. Vous pouvez suivre sa préparation sur cette page.");
                return "redirect:/compte/commandes/" + order.id();
            } catch (BusinessException | InvalidRequestException | ResourceNotFoundException e) {
                result.reject("order", e.getMessage());
            }
        }
        CartView view = cartService.view(cart);
        if (view.isEmpty()) {
            redirect.addFlashAttribute("error", "Votre panier est vide : choisissez vos plats avant de commander.");
            return "redirect:/menu";
        }
        populate(model, profile, view);
        return "public/checkout";
    }

    private void populate(Model model, CustomerResponse profile, CartView cart) {
        model.addAttribute("cart", cart);
        model.addAttribute("profile", profile);
        model.addAttribute("orderTypes", OrderType.values());
        model.addAttribute("tables", orderService.findDineInTablesForCustomer(profile.id()));
    }
}
