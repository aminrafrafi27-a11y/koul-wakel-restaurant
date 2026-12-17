package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.RoleName;
import jakarta.persistence.*;
import lombok.*;

/** Rôle applicatif (ADMIN, STAFF, DELIVERY_PERSON, CUSTOMER). */
@Entity
@Table(name = "roles")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Role {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, unique = true, length = 30)
    private RoleName name;

    public Role(RoleName name) {
        this.name = name;
    }
}
