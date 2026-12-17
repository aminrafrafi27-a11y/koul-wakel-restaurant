package com.koulwakel.restaurant.dto.contact;

import com.koulwakel.restaurant.entity.ContactMessage;

import java.time.LocalDateTime;

public record ContactMessageResponse(
        Long id,
        String fullName,
        String email,
        String phone,
        String subject,
        String message,
        boolean handled,
        LocalDateTime handledAt,
        LocalDateTime createdAt) {

    public static ContactMessageResponse from(ContactMessage m) {
        return new ContactMessageResponse(m.getId(), m.getFullName(), m.getEmail(), m.getPhone(), m.getSubject(),
                m.getMessage(), m.isHandled(), m.getHandledAt(), m.getCreatedAt());
    }
}
