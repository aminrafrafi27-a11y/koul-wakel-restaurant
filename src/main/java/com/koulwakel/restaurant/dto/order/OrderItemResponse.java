package com.koulwakel.restaurant.dto.order;

import com.koulwakel.restaurant.entity.OrderItem;

import java.math.BigDecimal;

public record OrderItemResponse(
        Long id,
        Long dishId,
        String dishName,
        String dishImageUrl,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(item.getId(), item.getDish().getId(), item.getDish().getName(),
                item.getDish().getImageUrl(), item.getQuantity(), item.getUnitPrice(), item.getLineTotal());
    }
}
