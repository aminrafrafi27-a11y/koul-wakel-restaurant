package com.koulwakel.restaurant.entity.enums;

/** État courant d'une table du restaurant. */
public enum TableStatus {
    DISPONIBLE("Disponible"),
    OCCUPEE("Occupée"),
    HORS_SERVICE("Hors service");

    private final String label;

    TableStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
