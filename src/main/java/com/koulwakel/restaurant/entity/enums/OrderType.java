package com.koulwakel.restaurant.entity.enums;

/** Type de commande. */
public enum OrderType {
    SUR_PLACE("Sur place"),
    A_EMPORTER("À emporter"),
    LIVRAISON("Livraison à domicile");

    private final String label;

    OrderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
