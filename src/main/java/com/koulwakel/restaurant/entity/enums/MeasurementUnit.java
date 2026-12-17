package com.koulwakel.restaurant.entity.enums;

/** Unité de mesure d'un ingrédient. */
public enum MeasurementUnit {
    KG("kg"),
    G("g"),
    L("L"),
    ML("mL"),
    PIECE("pièce");

    private final String label;

    MeasurementUnit(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
