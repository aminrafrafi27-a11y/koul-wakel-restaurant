package com.koulwakel.restaurant.repository.projection;

/** Activité d'un livreur : livraisons totales, réussies et échouées (SUM(CASE WHEN ...)). */
public record CourierStatsRow(Long deliveryPersonId, String firstName, String lastName,
                              Long deliveries, Long delivered, Long failed) {
}
