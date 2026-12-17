package com.koulwakel.restaurant.entity.enums;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Cycle de vie d'une commande.
 * <pre>
 * EN_ATTENTE -> CONFIRMEE -> EN_PREPARATION -> PRETE -> EN_LIVRAISON -> LIVREE   (livraison)
 *                                                 PRETE -> LIVREE                 (sur place / à emporter)
 * Annulation possible jusqu'au statut PRETE inclus.
 * </pre>
 */
public enum OrderStatus {
    EN_ATTENTE("En attente"),
    CONFIRMEE("Confirmée"),
    EN_PREPARATION("En préparation"),
    PRETE("Prête"),
    EN_LIVRAISON("En livraison"),
    /** Statut final : livrée à domicile, servie à table ou remise au client. */
    LIVREE("Livrée / Servie"),
    ANNULEE("Annulée");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public boolean isFinal() {
        return this == LIVREE || this == ANNULEE;
    }

    /** Statuts accessibles depuis celui-ci, quel que soit le type de commande. */
    public Set<OrderStatus> allowedTransitions() {
        return switch (this) {
            case EN_ATTENTE -> EnumSet.of(CONFIRMEE, ANNULEE);
            case CONFIRMEE -> EnumSet.of(EN_PREPARATION, ANNULEE);
            case EN_PREPARATION -> EnumSet.of(PRETE, ANNULEE);
            case PRETE -> EnumSet.of(EN_LIVRAISON, LIVREE, ANNULEE);
            case EN_LIVRAISON -> EnumSet.of(LIVREE);
            case LIVREE, ANNULEE -> Collections.emptySet();
        };
    }

    /** Statuts accessibles en tenant compte du type : seule une livraison passe par EN_LIVRAISON. */
    public Set<OrderStatus> nextStatusesFor(OrderType type) {
        Set<OrderStatus> next = allowedTransitions().isEmpty()
                ? EnumSet.noneOf(OrderStatus.class) : EnumSet.copyOf(allowedTransitions());
        if (this == PRETE) {
            next.remove(type == OrderType.LIVRAISON ? LIVREE : EN_LIVRAISON);
        }
        return next;
    }

    /** Étapes successives d'une commande de ce type (frise de suivi côté client). */
    public static List<OrderStatus> progressFor(OrderType type) {
        return type == OrderType.LIVRAISON
                ? List.of(EN_ATTENTE, CONFIRMEE, EN_PREPARATION, PRETE, EN_LIVRAISON, LIVREE)
                : List.of(EN_ATTENTE, CONFIRMEE, EN_PREPARATION, PRETE, LIVREE);
    }

    /** Libellé de l'étape finale selon le type : livrée à domicile, servie à table ou remise au comptoir. */
    public static String finalLabelFor(OrderType type) {
        return switch (type) {
            case LIVRAISON -> "Livrée";
            case SUR_PLACE -> "Servie";
            case A_EMPORTER -> "Remise";
        };
    }

    public boolean canTransitionTo(OrderStatus target, OrderType type) {
        return nextStatusesFor(type).contains(target);
    }
}
