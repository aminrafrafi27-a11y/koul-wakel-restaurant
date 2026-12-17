package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.menu.RecipeLineRequest;
import com.koulwakel.restaurant.dto.menu.RecipeLineResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.validation.Errors;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Recette d'un plat : quantité de chaque ingrédient pour une portion. Les lignes sans ingrédient sont ignorées. */
@Getter
@Setter
@NoArgsConstructor
public class RecipeForm {

    /** Lignes vides proposées en plus des lignes existantes. */
    private static final int EXTRA_LINES = 4;

    @Valid
    private List<Line> lines = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Line {
        private Long ingredientId;

        @DecimalMin(value = "0.001", message = "Quantité supérieure à 0")
        @DecimalMax(value = "10000", message = "Quantité trop élevée")
        @Digits(integer = 5, fraction = 3, message = "Trois décimales au maximum")
        private BigDecimal quantity;
    }

    public static RecipeForm from(List<RecipeLineResponse> recipe) {
        RecipeForm form = new RecipeForm();
        recipe.forEach(r -> {
            Line line = new Line();
            line.ingredientId = r.ingredientId();
            line.quantity = r.quantity();
            form.lines.add(line);
        });
        return form.withEmptyLines();
    }

    /** Retire les lignes entièrement vides puis en ajoute quelques-unes pour compléter la recette. */
    public RecipeForm withEmptyLines() {
        lines.removeIf(l -> l.ingredientId == null && l.quantity == null);
        for (int i = 0; i < EXTRA_LINES; i++) {
            lines.add(new Line());
        }
        return this;
    }

    /** Une ligne avec ingrédient mais sans quantité est une erreur ; une quantité sans ingrédient aussi. */
    public void validate(Errors errors) {
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            if (line.ingredientId != null && line.quantity == null) {
                errors.rejectValue("lines[" + i + "].quantity", "required", "Indiquez la quantité");
            }
            if (line.ingredientId == null && line.quantity != null) {
                errors.rejectValue("lines[" + i + "].ingredientId", "required", "Choisissez l'ingrédient");
            }
        }
    }

    public List<RecipeLineRequest> toRequest() {
        return lines.stream()
                .filter(l -> l.ingredientId != null && l.quantity != null)
                .map(l -> new RecipeLineRequest(l.ingredientId, l.quantity))
                .toList();
    }
}
