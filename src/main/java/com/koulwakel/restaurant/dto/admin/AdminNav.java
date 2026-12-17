package com.koulwakel.restaurant.dto.admin;

/**
 * Compteurs affichés en pastille dans la barre latérale de l'administration : ce qui attend une action.
 *
 * @param pendingOrders       commandes en attente de confirmation
 * @param activeOrders        commandes en cours (ni livrées ni annulées)
 * @param pendingReservations réservations à confirmer
 * @param waitingDeliveries   livraisons sans livreur
 * @param unreadMessages      messages de contact non traités
 * @param lowStock            ingrédients sous le seuil minimal
 */
public record AdminNav(long pendingOrders, long activeOrders, long pendingReservations, long waitingDeliveries,
                       long unreadMessages, long lowStock) {
}
