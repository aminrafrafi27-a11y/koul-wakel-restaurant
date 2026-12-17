package com.koulwakel.restaurant.entity.enums;

/** Statut administratif d'un livreur. */
public enum DeliveryPersonStatus {
    ACTIF("Actif"),
    INACTIF("Inactif"),
    EN_CONGE("En congé");

    private final String label;

    DeliveryPersonStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
