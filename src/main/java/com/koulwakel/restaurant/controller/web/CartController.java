package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.cart.Cart;
import com.koulwakel.restaurant.dto.cart.CartResponse;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.entity.enums.RoleName;
import com.koulwakel.restaurant.service.CartService;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.function.Supplier;

/**
 * Panier du site. Chaque action existe en deux variantes : formulaire classique (redirection, fonctionne sans
 * JavaScript) et appel JavaScript (en-tête X-Requested-With) qui renvoie le panier à jour en JSON.
 */
@Controller
@RequestMapping("/panier")
@RequiredArgsConstructor
public class CartController {

    private static final String AJAX = "X-Requested-With=XMLHttpRequest";

    private final CartService cartService;

    @GetMapping
    public String cart(@AuthenticationPrincipal AppUserDetails user, HttpSession session, Model model) {
        model.addAttribute("cart", cartService.view(SessionCart.of(session)));
        // Visiteur : le bouton mène à la connexion puis revient à la commande. Personnel / livreur : pas de commande en ligne.
        model.addAttribute("canOrderOnline", user == null || user.hasRole(RoleName.CUSTOMER));
        return "public/cart";
    }

    // ------------------------------------------------------------ Formulaires classiques

    @PostMapping("/ajouter")
    public String add(@RequestParam Long dishId, @RequestParam(defaultValue = "1") int quantity,
                      @RequestParam(required = false) String back, HttpSession session, RedirectAttributes redirect) {
        Cart cart = SessionCart.of(session);
        apply(redirect, () -> cartService.add(cart, dishId, quantity));
        return "redirect:" + SessionCart.safeBack(back, "/menu");
    }

    @PostMapping("/modifier")
    public String update(@RequestParam Long dishId, @RequestParam int quantity, HttpSession session,
                         RedirectAttributes redirect) {
        Cart cart = SessionCart.of(session);
        apply(redirect, () -> cartService.update(cart, dishId, quantity));
        return "redirect:/panier";
    }

    @PostMapping("/supprimer")
    public String remove(@RequestParam Long dishId, HttpSession session, RedirectAttributes redirect) {
        Cart cart = SessionCart.of(session);
        apply(redirect, () -> cartService.remove(cart, dishId));
        return "redirect:/panier";
    }

    @PostMapping("/vider")
    public String clear(HttpSession session, RedirectAttributes redirect) {
        SessionCart.of(session).clear();
        redirect.addFlashAttribute("success", "Votre panier a été vidé.");
        return "redirect:/panier";
    }

    // ------------------------------------------------------------ Appels JavaScript (JSON)

    @PostMapping(value = "/ajouter", headers = AJAX)
    @ResponseBody
    public ResponseEntity<CartResponse> addAjax(@RequestParam Long dishId, @RequestParam(defaultValue = "1") int quantity,
                                                HttpSession session) {
        Cart cart = SessionCart.of(session);
        return json(cart, () -> cartService.add(cart, dishId, quantity));
    }

    @PostMapping(value = "/modifier", headers = AJAX)
    @ResponseBody
    public ResponseEntity<CartResponse> updateAjax(@RequestParam Long dishId, @RequestParam int quantity, HttpSession session) {
        Cart cart = SessionCart.of(session);
        return json(cart, () -> cartService.update(cart, dishId, quantity));
    }

    @PostMapping(value = "/supprimer", headers = AJAX)
    @ResponseBody
    public ResponseEntity<CartResponse> removeAjax(@RequestParam Long dishId, HttpSession session) {
        Cart cart = SessionCart.of(session);
        return json(cart, () -> cartService.remove(cart, dishId));
    }

    private void apply(RedirectAttributes redirect, Supplier<String> action) {
        try {
            redirect.addFlashAttribute("success", action.get());
        } catch (BusinessException | InvalidRequestException | ResourceNotFoundException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
    }

    private ResponseEntity<CartResponse> json(Cart cart, Supplier<String> action) {
        HttpStatus status = HttpStatus.OK;
        String message;
        try {
            message = action.get();
        } catch (ResourceNotFoundException e) {
            status = HttpStatus.NOT_FOUND;
            message = e.getMessage();
        } catch (InvalidRequestException e) {
            status = HttpStatus.BAD_REQUEST;
            message = e.getMessage();
        } catch (BusinessException e) {
            status = HttpStatus.CONFLICT;
            message = e.getMessage();
        }
        return ResponseEntity.status(status).body(new CartResponse(message, cartService.view(cart)));
    }
}
