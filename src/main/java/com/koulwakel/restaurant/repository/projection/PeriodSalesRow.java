package com.koulwakel.restaurant.repository.projection;

import java.math.BigDecimal;

/**
 * Ligne de ventes agrégées par période (JPQL : GROUP BY sur EXTRACT(YEAR/MONTH/DAY ...)).
 * Les constructeurs secondaires servent aux regroupements par mois et par année.
 */
public record PeriodSalesRow(Integer year, Integer month, Integer day, Long orderCount, BigDecimal revenue) {

    /** Regroupement par mois. */
    public PeriodSalesRow(Integer year, Integer month, Long orderCount, BigDecimal revenue) {
        this(year, month, null, orderCount, revenue);
    }

    /** Regroupement par année. */
    public PeriodSalesRow(Integer year, Long orderCount, BigDecimal revenue) {
        this(year, null, null, orderCount, revenue);
    }
}
