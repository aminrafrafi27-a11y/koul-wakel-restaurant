package com.koulwakel.restaurant.repository.projection;

import java.math.BigDecimal;

/**
 * Projection par interface pour la requête SQL native des ventes par heure :
 * Spring Data associe chaque alias de colonne au getter correspondant.
 */
public interface HourlySalesView {

    Integer getHourOfDay();

    Long getOrderCount();

    BigDecimal getRevenue();
}
