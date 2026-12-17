package com.koulwakel.restaurant.dto.cart;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Panier conservé dans la session HTTP (visiteur ou client connecté) : uniquement les identifiants de plats et
 * les quantités. Les noms, prix et disponibilités sont relus en base à chaque affichage (voir CartService),
 * le client paie donc toujours le prix actuel.
 */
public class Cart implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Nom de l'attribut de session. */
    public static final String SESSION_ATTRIBUTE = "cart";
    public static final int MAX_QUANTITY_PER_DISH = 20;
    public static final int MAX_LINES = 30;

    private final LinkedHashMap<Long, Integer> items = new LinkedHashMap<>();

    /** Quantités par plat, dans l'ordre d'ajout (lecture seule). */
    public Map<Long, Integer> getItems() {
        return Collections.unmodifiableMap(items);
    }

    public int quantityOf(Long dishId) {
        return items.getOrDefault(dishId, 0);
    }

    public boolean contains(Long dishId) {
        return items.containsKey(dishId);
    }

    /** Remplace la quantité d'un plat ; 0 le retire. Les bornes sont vérifiées par CartService. */
    public void put(Long dishId, int quantity) {
        if (quantity <= 0) {
            items.remove(dishId);
        } else {
            items.put(dishId, quantity);
        }
    }

    public void remove(Long dishId) {
        items.remove(dishId);
    }

    public void clear() {
        items.clear();
    }

    public int getLineCount() {
        return items.size();
    }

    /** Nombre total de portions (pastille du panier dans la barre de navigation). */
    public int getCount() {
        return items.values().stream().mapToInt(Integer::intValue).sum();
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }
}
