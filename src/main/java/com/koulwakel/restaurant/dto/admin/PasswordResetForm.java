package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.user.PasswordResetRequest;
import com.koulwakel.restaurant.dto.validation.ValidPassword;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Nouveau mot de passe fixé par l'administrateur (compte oublié, départ d'un employé...). */
@Getter
@Setter
@NoArgsConstructor
public class PasswordResetForm {

    @ValidPassword
    private String newPassword;

    public PasswordResetRequest toRequest() {
        return new PasswordResetRequest(newPassword);
    }
}
