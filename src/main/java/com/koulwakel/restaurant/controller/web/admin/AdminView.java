package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Libellés et icônes des actions de l'administration, appelés dans les templates via {@code ${@adm...}}. */
@Component("adm")
public class AdminView {

    /** Verbe du bouton qui fait passer une commande au statut donné. */
    public String orderAction(OrderStatus target, OrderType type) {
        return switch (target) {
            case EN_ATTENTE -> "Remettre en attente";
            case CONFIRMEE -> "Confirmer";
            case EN_PREPARATION -> "Lancer la préparation";
            case PRETE -> "Marquer prête";
            case EN_LIVRAISON -> "Départ en livraison";
            case LIVREE -> switch (type) {
                case LIVRAISON -> "Marquer livrée";
                case SUR_PLACE -> "Marquer servie";
                case A_EMPORTER -> "Marquer remise";
            };
            case ANNULEE -> "Annuler";
        };
    }

    public String orderIcon(OrderStatus target) {
        return switch (target) {
            case EN_ATTENTE -> "fa-hourglass-half";
            case CONFIRMEE -> "fa-check";
            case EN_PREPARATION -> "fa-fire-burner";
            case PRETE -> "fa-bell-concierge";
            case EN_LIVRAISON -> "fa-motorcycle";
            case LIVREE -> "fa-circle-check";
            case ANNULEE -> "fa-xmark";
        };
    }

    public String typeIcon(OrderType type) {
        return switch (type) {
            case SUR_PLACE -> "fa-chair";
            case A_EMPORTER -> "fa-bag-shopping";
            case LIVRAISON -> "fa-motorcycle";
        };
    }

    /** Couleur fixe d'un type de commande (identique dans le graphique et dans sa légende). */
    public String typeColor(OrderType type) {
        return AdminCharts.TYPE_COLORS.get(type.ordinal());
    }

    /** Statuts proposés en boutons : l'annulation est traitée à part (bouton secondaire avec confirmation). */
    public List<OrderStatus> forwardStatuses(java.util.Collection<OrderStatus> next) {
        return next.stream().filter(s -> s != OrderStatus.ANNULEE).sorted().toList();
    }

    /**
     * Un livreur peut être affecté (ou remplacé) tant que la livraison n'est pas partie et que la commande est
     * confirmée, en préparation ou prête (mêmes règles que DeliveryService.assign).
     */
    public boolean canAssign(DeliveryResponse delivery) {
        return ASSIGNABLE_DELIVERY.contains(delivery.status()) && ASSIGNABLE_ORDER.contains(delivery.orderStatus());
    }

    private static final Set<DeliveryStatus> ASSIGNABLE_DELIVERY = EnumSet.of(DeliveryStatus.EN_ATTENTE, DeliveryStatus.ASSIGNEE);
    private static final Set<OrderStatus> ASSIGNABLE_ORDER =
            EnumSet.of(OrderStatus.CONFIRMEE, OrderStatus.EN_PREPARATION, OrderStatus.PRETE);

    /** Part d'une valeur dans un maximum, en pourcentage entier (barres de proportion des tableaux). */
    public int percent(BigDecimal value, BigDecimal max) {
        if (value == null || max == null || max.signum() == 0) {
            return 0;
        }
        return value.multiply(BigDecimal.valueOf(100)).divide(max, 0, RoundingMode.HALF_UP).intValue();
    }

    public int percent(long value, long max) {
        return max == 0 ? 0 : (int) Math.round(value * 100.0 / max);
    }

    /** « 1 table », « 3 tables ». */
    public String plural(long count, String singular, String plural) {
        return count + " " + (count > 1 ? plural : singular);
    }

    /** Date courte avec le jour : « jeu. 03/12/2026 ». */
    public String day(java.time.LocalDate date) {
        return date == null ? "" : date.format(DAY);
    }

    private static final java.time.format.DateTimeFormatter DAY =
            java.time.format.DateTimeFormatter.ofPattern("EEE dd/MM/yyyy", java.util.Locale.FRENCH);

    /** Lien « Répondre » d'un message de contact : ouvre la messagerie avec l'objet repris. */
    public String replyLink(String email, String subject) {
        String object = "Re : " + (subject == null || subject.isBlank() ? "votre message" : subject.trim());
        return "mailto:" + email + "?subject="
                + java.net.URLEncoder.encode(object, java.nio.charset.StandardCharsets.UTF_8).replace("+", "%20");
    }

    /** Quantité sans zéros inutiles : « 2,5 », « 12 », « 0,125 ». */
    public String qty(BigDecimal value) {
        if (value == null) {
            return "0";
        }
        BigDecimal clean = value.stripTrailingZeros();
        if (clean.scale() < 0) {
            clean = clean.setScale(0, RoundingMode.UNNECESSARY);
        }
        return clean.toPlainString().replace('.', ',');
    }
}
