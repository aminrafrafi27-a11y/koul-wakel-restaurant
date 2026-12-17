package com.koulwakel.restaurant.entity.enums;

/** Suivi d'une livraison. */
public enum DeliveryStatus {
    EN_ATTENTE("En attente d'affectation"),
    ASSIGNEE("Assignée"),
    EN_COURS("En cours"),
    LIVREE("Livrée"),
    /** Livraison échouée ou commande annulée. */
    ECHOUEE("Échouée / Annulée");

    private final String label;

    DeliveryStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
