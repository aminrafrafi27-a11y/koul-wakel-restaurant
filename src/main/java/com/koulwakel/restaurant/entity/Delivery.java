package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Livraison associée à une commande de type LIVRAISON. */
@Entity
@Table(name = "deliveries")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Delivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "delivery_person_id")
    private DeliveryPerson deliveryPerson;

    /** Nom de la personne à livrer (par défaut le client ; peut différer s'il commande pour quelqu'un d'autre). */
    @Column(name = "contact_name", length = 120)
    private String contactName;

    @Column(nullable = false, length = 255)
    private String address;

    /** Téléphone de contact pour cette livraison (peut différer de celui du client). */
    @Column(name = "contact_phone", nullable = false, length = 20)
    private String contactPhone;

    @Column(length = 500)
    private String instructions;

    @Builder.Default
    @Column(name = "delivery_fee", nullable = false, precision = 10, scale = 2)
    private BigDecimal deliveryFee = BigDecimal.ZERO;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryStatus status = DeliveryStatus.EN_ATTENTE;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "delivered_at")
    private LocalDateTime deliveredAt;
}
