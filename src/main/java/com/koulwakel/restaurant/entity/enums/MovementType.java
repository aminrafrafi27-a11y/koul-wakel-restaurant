package com.koulwakel.restaurant.entity.enums;

/** Sens d'un mouvement de stock. */
public enum MovementType {
    ENTREE("Entrée"),
    SORTIE("Sortie");

    private final String label;

    MovementType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
