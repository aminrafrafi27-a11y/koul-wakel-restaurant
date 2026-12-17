package com.koulwakel.restaurant.dto.account;

import com.koulwakel.restaurant.entity.Role;
import com.koulwakel.restaurant.entity.User;
import com.koulwakel.restaurant.entity.enums.RoleName;

import java.time.LocalDateTime;
import java.util.List;

/** Profil du compte connecté, avec les fiches client / livreur qui lui sont rattachées. */
public record AccountResponse(
        Long id,
        String username,
        String email,
        String fullName,
        List<RoleName> roles,
        List<String> roleLabels,
        Long customerId,
        Long deliveryPersonId,
        LocalDateTime createdAt) {

    public static AccountResponse from(User user, Long customerId, Long deliveryPersonId) {
        List<RoleName> roles = user.getRoles().stream().map(Role::getName).sorted().toList();
        return new AccountResponse(user.getId(), user.getUsername(), user.getEmail(), user.getFullName(), roles,
                roles.stream().map(RoleName::getLabel).toList(), customerId, deliveryPersonId, user.getCreatedAt());
    }
}
