package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.delivery.DeliveryPersonRequest;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonResponse;
import com.koulwakel.restaurant.entity.enums.DeliveryPersonStatus;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Formulaire d'un livreur (mêmes règles que {@link DeliveryPersonRequest}). */
@Getter
@Setter
@NoArgsConstructor
public class CourierForm {

    @NotBlank(message = "Le prénom est obligatoire")
    @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
    private String firstName;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
    private String lastName;

    @NotBlank(message = "Le téléphone est obligatoire")
    @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String phone;

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    private boolean available = true;

    @NotNull(message = "Choisissez un statut")
    private DeliveryPersonStatus status = DeliveryPersonStatus.ACTIF;

    public static CourierForm from(DeliveryPersonResponse person) {
        CourierForm form = new CourierForm();
        form.firstName = person.firstName();
        form.lastName = person.lastName();
        form.phone = person.phone();
        form.email = person.email();
        form.available = person.available();
        form.status = person.status();
        return form;
    }

    public DeliveryPersonRequest toRequest() {
        return new DeliveryPersonRequest(firstName, lastName, phone, email, available, status);
    }
}
