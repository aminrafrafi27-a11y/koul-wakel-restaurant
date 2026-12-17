package com.koulwakel.restaurant.dto.account;

import com.koulwakel.restaurant.dto.validation.ValidPassword;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Changement de son propre mot de passe (API et formulaire « Mon compte »). */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChangePasswordRequest {

    @NotBlank(message = "Le mot de passe actuel est obligatoire")
    private String currentPassword;

    @ValidPassword
    private String newPassword;

    @NotBlank(message = "Confirmez le nouveau mot de passe")
    private String confirmPassword;

    @AssertTrue(message = "Les deux mots de passe ne correspondent pas")
    public boolean isPasswordConfirmed() {
        return newPassword == null || newPassword.equals(confirmPassword);
    }
}
