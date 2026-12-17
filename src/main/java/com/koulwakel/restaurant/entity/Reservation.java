package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** Réservation d'une table. Un créneau dure {@link #DURATION_MINUTES} minutes. */
@Entity
@Table(name = "reservations", indexes = @Index(name = "idx_reservation_date", columnList = "reservation_date"))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Reservation {

    public static final int DURATION_MINUTES = 120;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 20)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "table_id", nullable = false)
    private DiningTable table;

    @Column(name = "reservation_date", nullable = false)
    private LocalDate reservationDate;

    @Column(name = "reservation_time", nullable = false)
    private LocalTime reservationTime;

    @Column(name = "party_size", nullable = false)
    private int partySize;

    @Column(length = 500)
    private String comment;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ReservationStatus status = ReservationStatus.EN_ATTENTE;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public LocalTime getEndTime() {
        return reservationTime.plusMinutes(DURATION_MINUTES);
    }
}
