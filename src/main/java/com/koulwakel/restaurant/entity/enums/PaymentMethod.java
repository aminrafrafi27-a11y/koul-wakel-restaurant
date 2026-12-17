package com.koulwakel.restaurant.entity.enums;

/** Paiement simulé : aucune passerelle bancaire réelle. */
public enum PaymentMethod {
    A_LA_LIVRAISON("Paiement à la livraison"),
    SUR_PLACE("Paiement sur place");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
