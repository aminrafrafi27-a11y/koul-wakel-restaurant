package com.koulwakel.restaurant.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.lang.annotation.*;

/**
 * Politique de mot de passe (contrainte composée) : 8 à 72 caractères, au moins une lettre et un chiffre.
 * 72 est la limite de l'algorithme BCrypt ; la limite en octets est revérifiée côté service.
 */
@NotBlank(message = "Le mot de passe est obligatoire")
@Size(min = 8, max = 72, message = "Le mot de passe doit contenir entre 8 et 72 caractères")
@Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).*$", message = "Le mot de passe doit contenir au moins une lettre et un chiffre")
@Documented
@Constraint(validatedBy = {})
@Target({ElementType.FIELD, ElementType.METHOD, ElementType.PARAMETER, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface ValidPassword {

    String message() default "Mot de passe invalide";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
