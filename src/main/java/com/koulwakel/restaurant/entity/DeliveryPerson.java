package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.DeliveryPersonStatus;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/** Livreur. Peut être lié à un compte (rôle DELIVERY_PERSON) pour consulter ses livraisons. */
@Entity
@Table(name = "delivery_persons")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DeliveryPerson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 60)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 60)
    private String lastName;

    @Column(nullable = false, length = 20)
    private String phone;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    /** Disponible pour une nouvelle course (passe à false pendant une livraison). */
    @Builder.Default
    @Column(nullable = false)
    private boolean available = true;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private DeliveryPersonStatus status = DeliveryPersonStatus.ACTIF;

    @OneToOne
    @JoinColumn(name = "user_id", unique = true)
    private User user;

    @Builder.Default
    @OneToMany(mappedBy = "deliveryPerson")
    private List<Delivery> deliveries = new ArrayList<>();

    public String getFullName() {
        return firstName + " " + lastName;
    }

    /** Peut recevoir une affectation : actif ET disponible. */
    public boolean canTakeDelivery() {
        return available && status == DeliveryPersonStatus.ACTIF;
    }
}
