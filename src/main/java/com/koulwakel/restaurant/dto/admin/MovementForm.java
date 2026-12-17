package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.stock.StockMovementRequest;
import com.koulwakel.restaurant.entity.enums.MovementType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Entrée (livraison fournisseur) ou sortie (perte, casse, inventaire) de stock saisie à la main. */
@Getter
@Setter
@NoArgsConstructor
public class MovementForm {

    @NotNull(message = "Choisissez un ingrédient")
    private Long ingredientId;

    @NotNull(message = "Choisissez entrée ou sortie")
    private MovementType type = MovementType.ENTREE;

    @NotNull(message = "La quantité est obligatoire")
    @DecimalMin(value = "0.001", message = "La quantité doit être supérieure à 0")
    @DecimalMax(value = "100000", message = "Quantité trop élevée")
    @Digits(integer = 6, fraction = 3, message = "Trois décimales au maximum")
    private BigDecimal quantity;

    @Size(max = 255, message = "Le motif ne doit pas dépasser 255 caractères")
    private String reason;

    public StockMovementRequest toRequest() {
        return new StockMovementRequest(ingredientId, type, quantity, reason);
    }
}
