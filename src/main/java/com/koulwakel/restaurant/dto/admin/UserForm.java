package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.user.UserCreateRequest;
import com.koulwakel.restaurant.dto.user.UserResponse;
import com.koulwakel.restaurant.dto.user.UserUpdateRequest;
import com.koulwakel.restaurant.entity.enums.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.validation.Errors;

import java.util.EnumSet;
import java.util.Set;

/**
 * Compte utilisateur modifié par l'administrateur. La création ajoute l'identifiant et le mot de passe
 * ({@link UserCreateForm}). Un compte client doit être rattaché à une fiche client, un compte livreur à une fiche livreur.
 */
@Getter
@Setter
@NoArgsConstructor
public class UserForm {

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    @NotBlank(message = "Le nom complet est obligatoire")
    @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
    private String fullName;

    @NotEmpty(message = "Cochez au moins un rôle")
    private Set<RoleName> roles = EnumSet.noneOf(RoleName.class);

    private boolean enabled = true;

    private Long customerId;

    private Long deliveryPersonId;

    public static UserForm from(UserResponse user) {
        UserForm form = new UserForm();
        form.email = user.email();
        form.fullName = user.fullName();
        form.roles = user.roles().isEmpty() ? EnumSet.noneOf(RoleName.class) : EnumSet.copyOf(user.roles());
        form.enabled = user.enabled();
        form.customerId = user.customerId();
        form.deliveryPersonId = user.deliveryPersonId();
        return form;
    }

    public UserUpdateRequest toUpdateRequest() {
        return new UserUpdateRequest(email, fullName, roles, enabled, linkedCustomer(), linkedCourier());
    }

    /** Fiche à choisir selon les rôles cochés (message affiché sous la liste concernée). */
    public void validate(Errors errors) {
        if (roles == null) {
            return;
        }
        if (roles.contains(RoleName.CUSTOMER) && customerId == null) {
            errors.rejectValue("customerId", "required", "Choisissez la fiche client de ce compte");
        }
        if (roles.contains(RoleName.DELIVERY_PERSON) && deliveryPersonId == null) {
            errors.rejectValue("deliveryPersonId", "required", "Choisissez la fiche livreur de ce compte");
        }
    }

    /** Les rattachements ne sont transmis que pour les rôles qui en ont besoin. */
    protected Long linkedCustomer() {
        return roles.contains(RoleName.CUSTOMER) ? customerId : null;
    }

    protected Long linkedCourier() {
        return roles.contains(RoleName.DELIVERY_PERSON) ? deliveryPersonId : null;
    }

    UserCreateRequest toCreateRequest(String username, String password) {
        return new UserCreateRequest(username, email, fullName, password, roles, enabled, linkedCustomer(), linkedCourier());
    }
}
