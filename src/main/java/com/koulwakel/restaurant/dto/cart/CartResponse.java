package com.koulwakel.restaurant.dto.cart;

/** Réponse JSON des actions du panier appelées en JavaScript (message à afficher + panier à jour). */
public record CartResponse(String message, CartView cart) {
}
