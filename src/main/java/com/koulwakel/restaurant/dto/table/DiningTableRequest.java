package com.koulwakel.restaurant.dto.table;

import com.koulwakel.restaurant.entity.enums.TableStatus;
import jakarta.validation.constraints.*;

public record DiningTableRequest(
        @NotNull(message = "Le numéro est obligatoire")
        @Min(value = 1, message = "Le numéro doit être supérieur à 0")
        Integer number,

        @NotNull(message = "La capacité est obligatoire")
        @Min(value = 1, message = "La capacité doit être d'au moins 1 personne")
        @Max(value = 20, message = "La capacité ne doit pas dépasser 20 personnes")
        Integer capacity,

        @NotBlank(message = "L'emplacement est obligatoire")
        @Size(max = 50, message = "L'emplacement ne doit pas dépasser 50 caractères")
        String location,

        /** Facultatif : DISPONIBLE par défaut. */
        TableStatus status) {
}
