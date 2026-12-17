package com.koulwakel.restaurant.entity.enums;

/** Rôles applicatifs (Spring Security : ROLE_xxx). */
public enum RoleName {
    ADMIN("Administrateur"),
    STAFF("Personnel"),
    DELIVERY_PERSON("Livreur"),
    CUSTOMER("Client");

    private final String label;

    RoleName(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
