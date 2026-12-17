package com.koulwakel.restaurant.dto.customer;

import com.koulwakel.restaurant.entity.Customer;

import java.time.LocalDateTime;

public record CustomerResponse(
        Long id,
        String firstName,
        String lastName,
        String fullName,
        String email,
        String phone,
        String address,
        boolean hasAccount,
        LocalDateTime createdAt) {

    public static CustomerResponse from(Customer c) {
        return new CustomerResponse(c.getId(), c.getFirstName(), c.getLastName(), c.getFullName(), c.getEmail(),
                c.getPhone(), c.getAddress(), c.getUser() != null, c.getCreatedAt());
    }
}
