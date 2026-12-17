package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.table.DiningTableRequest;
import com.koulwakel.restaurant.dto.table.DiningTableResponse;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Formulaire d'une table de la salle (mêmes règles que {@link DiningTableRequest}). */
@Getter
@Setter
@NoArgsConstructor
public class TableForm {

    @NotNull(message = "Le numéro est obligatoire")
    @Min(value = 1, message = "Le numéro doit être supérieur à 0")
    @Max(value = 999, message = "Le numéro ne doit pas dépasser 999")
    private Integer number;

    @NotNull(message = "La capacité est obligatoire")
    @Min(value = 1, message = "La capacité doit être d'au moins 1 personne")
    @Max(value = 20, message = "La capacité ne doit pas dépasser 20 personnes")
    private Integer capacity = 4;

    @NotBlank(message = "L'emplacement est obligatoire")
    @Size(max = 50, message = "L'emplacement ne doit pas dépasser 50 caractères")
    private String location;

    @NotNull(message = "Choisissez un état")
    private TableStatus status = TableStatus.DISPONIBLE;

    public static TableForm from(DiningTableResponse table) {
        TableForm form = new TableForm();
        form.number = table.number();
        form.capacity = table.capacity();
        form.location = table.location();
        form.status = table.status();
        return form;
    }

    public DiningTableRequest toRequest() {
        return new DiningTableRequest(number, capacity, location, status);
    }
}
