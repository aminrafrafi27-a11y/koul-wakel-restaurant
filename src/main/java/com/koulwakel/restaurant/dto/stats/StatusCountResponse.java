package com.koulwakel.restaurant.dto.stats;

import com.koulwakel.restaurant.entity.enums.OrderStatus;

public record StatusCountResponse(OrderStatus status, String label, long count) {
}
