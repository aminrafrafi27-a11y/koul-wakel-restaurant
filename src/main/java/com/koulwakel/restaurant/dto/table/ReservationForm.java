package com.koulwakel.restaurant.dto.table;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Formulaire de réservation du site (mêmes règles que {@link ReservationRequest}). Pour un client connecté,
 * les coordonnées sont pré-remplies depuis sa fiche et la réservation est enregistrée à son nom.
 */
@Getter
@Setter
@NoArgsConstructor
public class ReservationForm {

    @NotBlank(message = "Le prénom est obligatoire")
    @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
    private String firstName;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
    private String lastName;

    @NotBlank(message = "Le téléphone est obligatoire")
    @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String phone;

    @NotBlank(message = "L'email est obligatoire : il permet de retrouver et d'annuler la réservation")
    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    @NotNull(message = "Choisissez une date")
    @FutureOrPresent(message = "La date ne peut pas être passée")
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;

    @NotNull(message = "Choisissez une heure")
    @DateTimeFormat(pattern = "HH:mm")
    private LocalTime time;

    @NotNull(message = "Indiquez le nombre de personnes")
    @Min(value = 1, message = "Au moins 1 personne")
    @Max(value = 20, message = "20 personnes maximum : contactez-nous pour un groupe")
    private Integer partySize = 2;

    @Size(max = 500, message = "Le commentaire ne doit pas dépasser 500 caractères")
    private String comment;

    /** Table choisie parmi les tables disponibles ; vide = attribution automatique. */
    private Long tableId;

    public ReservationRequest toRequest() {
        return new ReservationRequest(firstName, lastName, phone, email, date, time, partySize, comment, tableId);
    }

    public CustomerReservationRequest toCustomerRequest() {
        return new CustomerReservationRequest(date, time, partySize, comment, tableId);
    }
}
