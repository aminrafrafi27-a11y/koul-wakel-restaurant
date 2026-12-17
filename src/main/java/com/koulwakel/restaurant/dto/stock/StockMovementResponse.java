package com.koulwakel.restaurant.dto.stock;

import com.koulwakel.restaurant.entity.StockMovement;
import com.koulwakel.restaurant.entity.enums.MovementType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record StockMovementResponse(
        Long id,
        Long ingredientId,
        String ingredientName,
        String unit,
        MovementType type,
        String typeLabel,
        BigDecimal quantity,
        String reason,
        LocalDateTime movementDate,
        Long orderId,
        String orderNumber) {

    public static StockMovementResponse from(StockMovement m) {
        var order = m.getOrder();
        return new StockMovementResponse(m.getId(), m.getIngredient().getId(), m.getIngredient().getName(),
                m.getIngredient().getUnit().getLabel(), m.getType(), m.getType().getLabel(), m.getQuantity(),
                m.getReason(), m.getMovementDate(),
                order != null ? order.getId() : null, order != null ? order.getOrderNumber() : null);
    }
}
