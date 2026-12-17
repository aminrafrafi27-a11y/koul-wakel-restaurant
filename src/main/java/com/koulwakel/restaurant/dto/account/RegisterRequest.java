package com.koulwakel.restaurant.dto.account;

import com.koulwakel.restaurant.dto.validation.ValidPassword;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Inscription d'un client. Classe (et non record) car elle sert aussi d'objet de formulaire Thymeleaf
 * ({@code th:field} a besoin d'accesseurs JavaBean).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class RegisterRequest {

    @NotBlank(message = "Le prénom est obligatoire")
    @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
    private String firstName;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
    private String lastName;

    @NotBlank(message = "L'identifiant est obligatoire")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
            message = "Identifiant : 3 à 50 caractères (lettres sans accent, chiffres, point, tiret ou souligné)")
    private String username;

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    @NotBlank(message = "Le téléphone est obligatoire")
    @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide")
    private String phone;

    @ValidPassword
    private String password;

    @NotBlank(message = "Confirmez le mot de passe")
    private String confirmPassword;

    @AssertTrue(message = "Les deux mots de passe ne correspondent pas")
    public boolean isPasswordConfirmed() {
        return password == null || password.equals(confirmPassword);
    }
}
