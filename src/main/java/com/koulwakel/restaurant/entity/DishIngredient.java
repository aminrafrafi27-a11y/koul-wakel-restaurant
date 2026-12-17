package com.koulwakel.restaurant.entity;

import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/**
 * Association Plat - Ingrédient portant un attribut (quantité nécessaire par portion).
 * Un @ManyToMany simple ne pourrait pas stocker cette quantité.
 */
@Entity
@Table(name = "dish_ingredients",
        uniqueConstraints = @UniqueConstraint(name = "uk_dish_ingredient", columnNames = {"dish_id", "ingredient_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class DishIngredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dish_id", nullable = false)
    private Dish dish;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ingredient_id", nullable = false)
    private Ingredient ingredient;

    /** Quantité par portion, exprimée dans l'unité de l'ingrédient. */
    @Column(name = "quantity_required", nullable = false, precision = 10, scale = 3)
    private BigDecimal quantityRequired;
}
