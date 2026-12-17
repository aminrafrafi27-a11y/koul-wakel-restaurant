package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.cart.Cart;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Données communes à toutes les pages du site (barre de navigation). */
@ControllerAdvice(basePackageClasses = WebModelAdvice.class)
public class WebModelAdvice {

    /** Nombre de portions dans le panier (pastille de l'icône panier). */
    @ModelAttribute("cartCount")
    public int cartCount(HttpServletRequest request) {
        Cart cart = SessionCart.peek(request);
        return cart == null ? 0 : cart.getCount();
    }

    /** Chemin de la page courante (lien actif de la navigation). */
    @ModelAttribute("currentPath")
    public String currentPath(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    /** Chemin et paramètres de la page courante : adresse de retour après un ajout au panier. */
    @ModelAttribute("currentUrl")
    public String currentUrl(HttpServletRequest request) {
        String path = currentPath(request);
        return request.getQueryString() == null ? path : path + "?" + request.getQueryString();
    }
}
