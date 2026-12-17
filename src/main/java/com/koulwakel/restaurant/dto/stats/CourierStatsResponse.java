package com.koulwakel.restaurant.dto.stats;

/** Activité d'un livreur sur la période et taux de réussite (livrées / livraisons terminées). */
public record CourierStatsResponse(Long deliveryPersonId, String fullName, long deliveries, long delivered,
                                   long failed, Double successRatePercent) {
}
