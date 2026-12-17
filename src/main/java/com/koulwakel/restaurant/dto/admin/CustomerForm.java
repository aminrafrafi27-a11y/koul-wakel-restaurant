package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.customer.CustomerRequest;
import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Fiche client saisie par le personnel (mêmes règles que {@link CustomerRequest}). */
@Getter
@Setter
@NoArgsConstructor
public class CustomerForm {

    @NotBlank(message = "Le prénom est obligatoire")
    @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
    private String firstName;

    @NotBlank(message = "Le nom est obligatoire")
    @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
    private String lastName;

    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    @NotBlank(message = "Le téléphone est obligatoire")
    @Pattern(regexp = "^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String phone;

    @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
    private String address;

    public static CustomerForm from(CustomerResponse customer) {
        CustomerForm form = new CustomerForm();
        form.firstName = customer.firstName();
        form.lastName = customer.lastName();
        form.email = customer.email();
        form.phone = customer.phone();
        form.address = customer.address();
        return form;
    }

    public CustomerRequest toRequest() {
        return new CustomerRequest(firstName, lastName, email == null || email.isBlank() ? null : email.trim(), phone, address);
    }
}
