package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.stock.IngredientRequest;
import com.koulwakel.restaurant.dto.stock.IngredientResponse;
import com.koulwakel.restaurant.entity.enums.MeasurementUnit;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Formulaire d'un ingrédient (mêmes règles que {@link IngredientRequest}). La quantité initiale ne sert qu'à la
 * création : ensuite le stock ne bouge que par des entrées et des sorties enregistrées.
 */
@Getter
@Setter
@NoArgsConstructor
public class IngredientForm {

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
    private String name;

    @NotNull(message = "Choisissez une unité")
    private MeasurementUnit unit = MeasurementUnit.KG;

    @NotNull(message = "Le seuil minimal est obligatoire")
    @DecimalMin(value = "0", message = "Le seuil minimal doit être positif")
    @Digits(integer = 7, fraction = 3, message = "Trois décimales au maximum")
    private BigDecimal minimumThreshold;

    @NotNull(message = "Le prix unitaire est obligatoire")
    @DecimalMin(value = "0", message = "Le prix unitaire doit être positif")
    @DecimalMax(value = "99999", message = "Prix unitaire trop élevé")
    @Digits(integer = 5, fraction = 3, message = "Trois décimales au maximum")
    private BigDecimal unitPrice;

    @Size(max = 120, message = "Le fournisseur ne doit pas dépasser 120 caractères")
    private String supplier;

    @DecimalMin(value = "0", message = "La quantité initiale doit être positive")
    @Digits(integer = 7, fraction = 3, message = "Trois décimales au maximum")
    private BigDecimal initialQuantity;

    public static IngredientForm from(IngredientResponse ingredient) {
        IngredientForm form = new IngredientForm();
        form.name = ingredient.name();
        form.unit = ingredient.unit();
        form.minimumThreshold = ingredient.minimumThreshold();
        form.unitPrice = ingredient.unitPrice();
        form.supplier = ingredient.supplier();
        return form;
    }

    public IngredientRequest toRequest() {
        return new IngredientRequest(name, unit, minimumThreshold, unitPrice, supplier, initialQuantity);
    }
}
