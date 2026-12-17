package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.menu.DishRequest;
import com.koulwakel.restaurant.dto.menu.DishResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Formulaire d'un plat (mêmes règles que {@link DishRequest}) ; la photo est envoyée à part dans le même formulaire. */
@Getter
@Setter
@NoArgsConstructor
public class DishForm {

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
    private String name;

    @Size(max = 1000, message = "La description ne doit pas dépasser 1000 caractères")
    private String description;

    @NotNull(message = "Le prix est obligatoire")
    @DecimalMin(value = "0.01", message = "Le prix doit être supérieur à 0")
    @DecimalMax(value = "9999.99", message = "Le prix ne doit pas dépasser 9 999,99 DT")
    @Digits(integer = 4, fraction = 2, message = "Le prix accepte deux décimales au maximum")
    private BigDecimal price;

    @Size(max = 500, message = "L'adresse de l'image ne doit pas dépasser 500 caractères")
    private String imageUrl;

    private boolean available = true;

    private boolean featured;

    @NotNull(message = "Le temps de préparation est obligatoire")
    @Min(value = 1, message = "Le temps de préparation doit être d'au moins 1 minute")
    @Max(value = 240, message = "Le temps de préparation ne doit pas dépasser 240 minutes")
    private Integer preparationTime = 15;

    @NotNull(message = "Choisissez une catégorie")
    private Long categoryId;

    public static DishForm from(DishResponse dish) {
        DishForm form = new DishForm();
        form.name = dish.name();
        form.description = dish.description();
        form.price = dish.price();
        form.imageUrl = dish.imageUrl();
        form.available = dish.available();
        form.featured = dish.featured();
        form.preparationTime = dish.preparationTime();
        form.categoryId = dish.categoryId();
        return form;
    }

    public DishRequest toRequest() {
        return new DishRequest(name, description, price, imageUrl, available, featured, preparationTime, categoryId);
    }
}
