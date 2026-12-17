package com.koulwakel.restaurant.dto.table;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Demande de réservation. Le client est retrouvé par email (ou téléphone) ou créé automatiquement.
 * Si {@code tableId} est absent, la plus petite table libre et suffisante est attribuée.
 */
public record ReservationRequest(
        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
        String lastName,

        @NotBlank(message = "Le téléphone est obligatoire")
        @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide")
        String phone,

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Adresse email invalide")
        @Size(max = 120)
        String email,

        @NotNull(message = "La date est obligatoire")
        @FutureOrPresent(message = "La date ne peut pas être passée")
        LocalDate date,

        @NotNull(message = "L'heure est obligatoire")
        LocalTime time,

        @NotNull(message = "Le nombre de personnes est obligatoire")
        @Min(value = 1, message = "Au moins 1 personne")
        @Max(value = 20, message = "20 personnes maximum : contactez-nous pour un groupe")
        Integer partySize,

        @Size(max = 500, message = "Le commentaire ne doit pas dépasser 500 caractères")
        String comment,

        Long tableId) {
}
