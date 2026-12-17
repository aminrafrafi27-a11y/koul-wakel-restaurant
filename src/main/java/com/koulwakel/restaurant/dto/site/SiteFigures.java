package com.koulwakel.restaurant.dto.site;

/** Chiffres clés du restaurant affichés sur le site, calculés en base. */
public record SiteFigures(
        long availableDishes,
        long tables,
        long seats,
        long servedOrders) {
}
