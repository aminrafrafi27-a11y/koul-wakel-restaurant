package com.koulwakel.restaurant.dto.cart;

import com.koulwakel.restaurant.entity.enums.OrderType;

import java.math.BigDecimal;
import java.util.List;

/**
 * Panier prêt à afficher : lignes, sous-total et totaux selon le type de commande.
 *
 * @param subtotal         somme des lignes disponibles (les plats devenus indisponibles ne sont pas comptés)
 * @param deliveryFee      frais appliqués à une livraison à domicile
 * @param hasUnavailable   au moins un plat n'est plus disponible : il doit être retiré avant de commander
 * @param preparationTime  temps de préparation estimé (le plat le plus long), en minutes
 */
public record CartView(
        List<CartLine> lines,
        int itemCount,
        BigDecimal subtotal,
        BigDecimal deliveryFee,
        boolean hasUnavailable,
        int preparationTime) {

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    /** Total à payer : sous-total, plus les frais de livraison pour une livraison à domicile. */
    public BigDecimal totalFor(OrderType type) {
        return type == OrderType.LIVRAISON ? subtotal.add(deliveryFee) : subtotal;
    }

    public BigDecimal getDeliveryTotal() {
        return totalFor(OrderType.LIVRAISON);
    }
}
