package com.koulwakel.restaurant.dto.order;

import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.entity.Order;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.entity.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/**
 * Détail d'une commande.
 *
 * @param nextStatuses statuts accessibles depuis le statut courant (pour les boutons d'action de l'interface)
 */
public record OrderResponse(
        Long id,
        String orderNumber,
        LocalDateTime orderDate,
        OrderType type,
        String typeLabel,
        OrderStatus status,
        String statusLabel,
        Set<OrderStatus> nextStatuses,
        PaymentMethod paymentMethod,
        String paymentLabel,
        boolean paid,
        String notes,
        BigDecimal totalAmount,
        boolean stockDeducted,
        Long customerId,
        String customerName,
        String customerPhone,
        Long tableId,
        Integer tableNumber,
        List<OrderItemResponse> items,
        DeliveryResponse delivery) {

    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getOrderNumber(), o.getOrderDate(),
                o.getType(), o.getType().getLabel(),
                o.getStatus(), o.getStatus().getLabel(), o.getStatus().nextStatusesFor(o.getType()),
                o.getPaymentMethod(), o.getPaymentMethod().getLabel(), o.isPaid(),
                o.getNotes(), o.getTotalAmount(), o.isStockDeducted(),
                o.getCustomer().getId(), o.getCustomer().getFullName(), o.getCustomer().getPhone(),
                o.getTable() != null ? o.getTable().getId() : null,
                o.getTable() != null ? o.getTable().getNumber() : null,
                o.getItems().stream().map(OrderItemResponse::from).toList(),
                o.getDelivery() != null ? DeliveryResponse.from(o.getDelivery()) : null);
    }
}
