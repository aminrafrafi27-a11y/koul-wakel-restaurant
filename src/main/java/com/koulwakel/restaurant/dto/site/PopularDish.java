package com.koulwakel.restaurant.dto.site;

import com.koulwakel.restaurant.dto.menu.DishResponse;

/** Plat mis en avant sur l'accueil avec le nombre de portions vendues sur la période (0 = sélection du chef). */
public record PopularDish(DishResponse dish, long quantitySold) {
}
