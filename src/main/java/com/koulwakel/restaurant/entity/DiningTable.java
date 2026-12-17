package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.TableStatus;
import jakarta.persistence.*;
import lombok.*;

/** Table physique du restaurant. */
@Entity
@Table(name = "dining_tables")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DiningTable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private int number;

    @Column(nullable = false)
    private int capacity;

    /** Zone : Salle, Terrasse, Salon privé... */
    @Column(nullable = false, length = 50)
    private String location;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TableStatus status = TableStatus.DISPONIBLE;
}
