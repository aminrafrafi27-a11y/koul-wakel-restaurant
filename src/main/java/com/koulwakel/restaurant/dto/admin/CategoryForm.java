package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.menu.CategoryRequest;
import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Formulaire d'une catégorie de la carte (mêmes règles que {@link CategoryRequest}). */
@Getter
@Setter
@NoArgsConstructor
public class CategoryForm {

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 80, message = "Le nom ne doit pas dépasser 80 caractères")
    private String name;

    @Size(max = 500, message = "La description ne doit pas dépasser 500 caractères")
    private String description;

    @Size(max = 500, message = "L'adresse de l'image ne doit pas dépasser 500 caractères")
    private String imageUrl;

    @PositiveOrZero(message = "L'ordre d'affichage doit être positif")
    private Integer displayOrder;

    public static CategoryForm from(CategoryResponse category) {
        CategoryForm form = new CategoryForm();
        form.name = category.name();
        form.description = category.description();
        form.imageUrl = category.imageUrl();
        form.displayOrder = category.displayOrder();
        return form;
    }

    public CategoryRequest toRequest() {
        return new CategoryRequest(name, description, imageUrl, displayOrder);
    }
}
