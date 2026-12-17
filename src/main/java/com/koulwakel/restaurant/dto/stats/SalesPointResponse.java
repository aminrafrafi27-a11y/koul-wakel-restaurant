package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;

/**
 * Point d'une série de ventes (graphiques).
 *
 * @param period clé ISO de la période : "2026-11-05", "2026-11" ou "2026"
 * @param label  libellé d'affichage : "05/11", "nov. 2026", "2026"
 */
public record SalesPointResponse(String period, String label, long orderCount, BigDecimal revenue) {
}
