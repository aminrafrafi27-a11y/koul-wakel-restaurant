package com.koulwakel.restaurant.dto.user;

import com.koulwakel.restaurant.entity.Customer;
import com.koulwakel.restaurant.entity.DeliveryPerson;
import com.koulwakel.restaurant.entity.Role;
import com.koulwakel.restaurant.entity.User;
import com.koulwakel.restaurant.entity.enums.RoleName;

import java.time.LocalDateTime;
import java.util.List;

/** Compte utilisateur vu par l'administrateur (jamais de mot de passe, même chiffré). */
public record UserResponse(
        Long id,
        String username,
        String email,
        String fullName,
        boolean enabled,
        List<RoleName> roles,
        List<String> roleLabels,
        Long customerId,
        String customerName,
        Long deliveryPersonId,
        String deliveryPersonName,
        LocalDateTime createdAt) {

    public static UserResponse from(User user, Customer customer, DeliveryPerson deliveryPerson) {
        List<RoleName> roles = user.getRoles().stream().map(Role::getName).sorted().toList();
        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), user.isEnabled(),
                roles, roles.stream().map(RoleName::getLabel).toList(),
                customer != null ? customer.getId() : null, customer != null ? customer.getFullName() : null,
                deliveryPerson != null ? deliveryPerson.getId() : null,
                deliveryPerson != null ? deliveryPerson.getFullName() : null,
                user.getCreatedAt());
    }
}
