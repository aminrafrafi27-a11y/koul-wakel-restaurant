package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Indicateurs d'une période. Le chiffre d'affaires ne compte que les commandes LIVREE (payées).
 *
 * @param previousRevenue       chiffre d'affaires de la période précédente de même durée
 * @param revenueGrowthPercent  évolution en % par rapport à la période précédente (null si celle-ci est nulle)
 */
public record PeriodSummaryResponse(
        LocalDate from,
        LocalDate to,
        BigDecimal revenue,
        long deliveredOrders,
        long totalOrders,
        long cancelledOrders,
        BigDecimal averageBasket,
        long reservations,
        long newCustomers,
        BigDecimal previousRevenue,
        Double revenueGrowthPercent) {
}
