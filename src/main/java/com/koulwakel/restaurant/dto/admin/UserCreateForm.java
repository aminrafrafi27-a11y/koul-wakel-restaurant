package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.user.UserCreateRequest;
import com.koulwakel.restaurant.dto.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Création d'un compte : identifiant et mot de passe initial en plus des informations modifiables. */
@Getter
@Setter
@NoArgsConstructor
public class UserCreateForm extends UserForm {

    @NotBlank(message = "L'identifiant est obligatoire")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$",
            message = "Identifiant : 3 à 50 caractères (lettres sans accent, chiffres, point, tiret ou souligné)")
    private String username;

    @ValidPassword
    private String password;

    public UserCreateRequest toCreateRequest() {
        return toCreateRequest(username, password);
    }
}
