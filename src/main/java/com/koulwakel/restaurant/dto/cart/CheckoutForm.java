package com.koulwakel.restaurant.dto.cart;

import com.koulwakel.restaurant.entity.enums.OrderType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Formulaire de validation de commande. Les champs obligatoires dépendent du type de commande :
 * une table pour « sur place », le nom, le téléphone et l'adresse pour une livraison.
 */
@Getter
@Setter
@NoArgsConstructor
public class CheckoutForm {

    @NotNull(message = "Choisissez le type de commande")
    private OrderType type;

    private Long tableId;

    @Size(max = 120, message = "Le nom ne doit pas dépasser 120 caractères")
    private String contactName;

    @Pattern(regexp = "^$|^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String contactPhone;

    @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
    private String address;

    @Size(max = 500, message = "Les instructions ne doivent pas dépasser 500 caractères")
    private String instructions;

    @Size(max = 500, message = "Les remarques ne doivent pas dépasser 500 caractères")
    private String notes;

    @AssertTrue(message = "Choisissez une table disponible")
    public boolean isTableProvided() {
        return type != OrderType.SUR_PLACE || tableId != null;
    }

    @AssertTrue(message = "Indiquez le nom de la personne à livrer")
    public boolean isContactNameProvided() {
        return type != OrderType.LIVRAISON || !isBlank(contactName);
    }

    @AssertTrue(message = "Le téléphone est obligatoire pour une livraison")
    public boolean isContactPhoneProvided() {
        return type != OrderType.LIVRAISON || !isBlank(contactPhone);
    }

    @AssertTrue(message = "L'adresse de livraison est obligatoire")
    public boolean isAddressProvided() {
        return type != OrderType.LIVRAISON || !isBlank(address);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
