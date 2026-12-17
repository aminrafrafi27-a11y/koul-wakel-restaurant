package com.koulwakel.restaurant.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

/** Catégorie de la carte (Entrées, Plats, Desserts...). */
@Entity
@Table(name = "categories")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Builder.Default
    @Column(name = "display_order", nullable = false)
    private int displayOrder = 0;

    /** Pas de cascade REMOVE : supprimer une catégorie ne doit jamais supprimer ses plats. */
    @Builder.Default
    @OneToMany(mappedBy = "category")
    private List<Dish> dishes = new ArrayList<>();
}
