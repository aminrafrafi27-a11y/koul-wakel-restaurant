package com.koulwakel.restaurant.dto.customer;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CustomerRequest(
        @NotBlank(message = "Le prénom est obligatoire")
        @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
        String firstName,

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
        String lastName,

        @Email(message = "Adresse email invalide")
        @Size(max = 120)
        String email,

        @NotBlank(message = "Le téléphone est obligatoire")
        @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide")
        String phone,

        @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
        String address) {
}
