package com.koulwakel.restaurant.dto.table;

import com.koulwakel.restaurant.entity.Reservation;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record ReservationResponse(
        Long id,
        String reference,
        Long customerId,
        String customerName,
        String customerPhone,
        String customerEmail,
        Long tableId,
        int tableNumber,
        String tableLocation,
        LocalDate date,
        LocalTime time,
        LocalTime endTime,
        int partySize,
        String comment,
        ReservationStatus status,
        String statusLabel,
        LocalDateTime createdAt) {

    public static ReservationResponse from(Reservation r) {
        return new ReservationResponse(r.getId(), r.getReference(),
                r.getCustomer().getId(), r.getCustomer().getFullName(), r.getCustomer().getPhone(), r.getCustomer().getEmail(),
                r.getTable().getId(), r.getTable().getNumber(), r.getTable().getLocation(),
                r.getReservationDate(), r.getReservationTime(), r.getEndTime(), r.getPartySize(), r.getComment(),
                r.getStatus(), r.getStatus().getLabel(), r.getCreatedAt());
    }
}
