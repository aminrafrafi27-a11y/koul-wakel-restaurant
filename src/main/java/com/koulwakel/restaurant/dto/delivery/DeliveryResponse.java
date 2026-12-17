package com.koulwakel.restaurant.dto.delivery;

import com.koulwakel.restaurant.entity.Delivery;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.entity.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DeliveryResponse(
        Long id,
        Long orderId,
        String orderNumber,
        OrderStatus orderStatus,
        BigDecimal orderTotal,
        LocalDateTime orderDate,
        String customerName,
        String contactName,
        String address,
        String contactPhone,
        String instructions,
        BigDecimal deliveryFee,
        DeliveryStatus status,
        String statusLabel,
        Long deliveryPersonId,
        String deliveryPersonName,
        LocalDateTime assignedAt,
        LocalDateTime deliveredAt) {

    public static DeliveryResponse from(Delivery d) {
        var order = d.getOrder();
        var person = d.getDeliveryPerson();
        return new DeliveryResponse(d.getId(), order.getId(), order.getOrderNumber(), order.getStatus(),
                order.getTotalAmount(), order.getOrderDate(), order.getCustomer().getFullName(),
                d.getContactName() != null ? d.getContactName() : order.getCustomer().getFullName(),
                d.getAddress(), d.getContactPhone(), d.getInstructions(), d.getDeliveryFee(),
                d.getStatus(), d.getStatus().getLabel(),
                person != null ? person.getId() : null, person != null ? person.getFullName() : null,
                d.getAssignedAt(), d.getDeliveredAt());
    }
}
