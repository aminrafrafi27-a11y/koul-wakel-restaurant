package com.koulwakel.restaurant.dto.delivery;

import com.koulwakel.restaurant.entity.DeliveryPerson;
import com.koulwakel.restaurant.entity.enums.DeliveryPersonStatus;

public record DeliveryPersonResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String phone,
        String email,
        boolean available,
        DeliveryPersonStatus status,
        String statusLabel,
        boolean canTakeDelivery,
        boolean hasAccount) {

    public static DeliveryPersonResponse from(DeliveryPerson p) {
        return new DeliveryPersonResponse(p.getId(), p.getFirstName(), p.getLastName(), p.getFullName(),
                p.getPhone(), p.getEmail(), p.isAvailable(), p.getStatus(), p.getStatus().getLabel(),
                p.canTakeDelivery(), p.getUser() != null);
    }
}
