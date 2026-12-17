package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.cart.Cart;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** Accès au panier rangé dans la session HTTP (créé au premier ajout). */
final class SessionCart {

    private SessionCart() {
    }

    /** Panier de la session, créé s'il n'existe pas encore. */
    static Cart of(HttpSession session) {
        Object existing = session.getAttribute(Cart.SESSION_ATTRIBUTE);
        if (existing instanceof Cart cart) {
            return cart;
        }
        Cart cart = new Cart();
        session.setAttribute(Cart.SESSION_ATTRIBUTE, cart);
        return cart;
    }

    /** Panier existant, sans créer de session (affichage de la pastille dans la barre de navigation). */
    static Cart peek(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object cart = session == null ? null : session.getAttribute(Cart.SESSION_ATTRIBUTE);
        return cart instanceof Cart c ? c : null;
    }

    /**
     * Adresse de retour après une action de formulaire : uniquement un chemin local du site
     * (jamais une URL externe), sinon la page indiquée par défaut.
     */
    static String safeBack(String back, String fallback) {
        if (back == null || !back.startsWith("/") || back.startsWith("//") || back.contains("\\")
                || back.contains("\r") || back.contains("\n")) {
            return fallback;
        }
        return back;
    }
}
