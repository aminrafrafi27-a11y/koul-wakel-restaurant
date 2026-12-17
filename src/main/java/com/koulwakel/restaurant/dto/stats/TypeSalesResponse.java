package com.koulwakel.restaurant.dto.stats;

import com.koulwakel.restaurant.entity.enums.OrderType;

import java.math.BigDecimal;

public record TypeSalesResponse(OrderType type, String label, long orderCount, BigDecimal revenue, double sharePercent) {
}
