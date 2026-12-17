package com.koulwakel.restaurant.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Plat de la carte. */
@Entity
@Table(name = "dishes", indexes = {
        @Index(name = "idx_dish_name", columnList = "name"),
        @Index(name = "idx_dish_available", columnList = "available")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Dish {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 120)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Builder.Default
    @Column(nullable = false)
    private boolean available = true;

    /** Plat mis en avant sur la page d'accueil. */
    @Builder.Default
    @Column(nullable = false)
    private boolean featured = false;

    /** Temps de préparation estimé, en minutes. */
    @Column(name = "preparation_time", nullable = false)
    private int preparationTime;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** Recette : ingrédients nécessaires et quantités par portion. */
    @Builder.Default
    @OneToMany(mappedBy = "dish", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<DishIngredient> ingredients = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public void addIngredient(Ingredient ingredient, BigDecimal quantity) {
        ingredients.add(DishIngredient.builder()
                .dish(this).ingredient(ingredient).quantityRequired(quantity).build());
    }
}
