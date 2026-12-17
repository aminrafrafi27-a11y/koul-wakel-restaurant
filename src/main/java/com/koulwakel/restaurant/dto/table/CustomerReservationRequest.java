package com.koulwakel.restaurant.dto.table;

import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.time.LocalTime;

/** Réservation par un client connecté : ses coordonnées sont celles de sa fiche client. */
public record CustomerReservationRequest(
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
