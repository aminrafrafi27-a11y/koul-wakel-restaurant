package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.MeasurementUnit;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

/** Ingrédient géré en stock. */
@Entity
@Table(name = "ingredients")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Ingredient {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(name = "quantity_in_stock", nullable = false, precision = 12, scale = 3)
    private BigDecimal quantityInStock;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private MeasurementUnit unit;

    @Column(name = "minimum_threshold", nullable = false, precision = 12, scale = 3)
    private BigDecimal minimumThreshold;

    @Column(name = "unit_price", nullable = false, precision = 10, scale = 3)
    private BigDecimal unitPrice;

    @Column(length = 120)
    private String supplier;

    /** Verrou optimiste : protège le stock contre les mises à jour concurrentes. */
    @Version
    private Long version;

    /** Alerte : la quantité a atteint (ou passé) le seuil minimal. */
    public boolean isLowStock() {
        return quantityInStock != null && minimumThreshold != null
                && quantityInStock.compareTo(minimumThreshold) <= 0;
    }
}
