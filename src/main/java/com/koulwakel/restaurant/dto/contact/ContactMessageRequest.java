package com.koulwakel.restaurant.dto.contact;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Formulaire de contact du site. */
@Getter
@Setter
@NoArgsConstructor
public class ContactMessageRequest {

    @NotBlank(message = "Indiquez votre nom")
    @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
    private String fullName;

    @NotBlank(message = "Indiquez votre email pour que nous puissions vous répondre")
    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    @Pattern(regexp = "^$|^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String phone;

    @NotBlank(message = "Choisissez un sujet")
    @Size(max = 150, message = "Le sujet ne doit pas dépasser 150 caractères")
    private String subject;

    @NotBlank(message = "Écrivez votre message")
    @Size(min = 10, max = 2000, message = "Le message doit contenir entre 10 et 2000 caractères")
    private String message;
}
