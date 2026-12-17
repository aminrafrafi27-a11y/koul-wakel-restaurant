package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;

/** Ventes par heure de la journée (heures d'affluence). */
public record HourlySalesResponse(int hour, String label, long orderCount, BigDecimal revenue) {
}
