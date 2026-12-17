package com.koulwakel.restaurant.dto.stats;

import java.math.BigDecimal;

/** Nombre de commandes (hors annulées) et montant dépensé par client. */
public record CustomerRankingResponse(int rank, Long customerId, String fullName, long orderCount,
                                      BigDecimal totalSpent, BigDecimal averageBasket) {
}
