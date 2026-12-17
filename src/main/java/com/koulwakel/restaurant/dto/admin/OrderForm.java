package com.koulwakel.restaurant.dto.admin;

import com.koulwakel.restaurant.dto.customer.CustomerRequest;
import com.koulwakel.restaurant.dto.order.DeliveryInfoRequest;
import com.koulwakel.restaurant.dto.order.OrderItemRequest;
import com.koulwakel.restaurant.dto.order.OrderRequest;
import com.koulwakel.restaurant.entity.enums.OrderType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.validation.Errors;

import java.util.ArrayList;
import java.util.List;

/**
 * Commande saisie par le personnel (téléphone, comptoir, salle). Le client est choisi dans le fichier ou saisi ;
 * les lignes vides sont ignorées. Les règles propres à chaque type (table, adresse) sont vérifiées par
 * {@link #validate(Errors)} pour afficher l'erreur sous le bon champ.
 */
@Getter
@Setter
@NoArgsConstructor
public class OrderForm {

    public static final int LINES = 8;

    @NotNull(message = "Choisissez le type de commande")
    private OrderType type = OrderType.SUR_PLACE;

    /** Client existant ; vide = nouveau client saisi ci-dessous. */
    private Long customerId;

    @Size(max = 60, message = "Le prénom ne doit pas dépasser 60 caractères")
    private String firstName;

    @Size(max = 60, message = "Le nom ne doit pas dépasser 60 caractères")
    private String lastName;

    @Pattern(regexp = "^$|^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String phone;

    @Email(message = "Adresse email invalide")
    @Size(max = 120, message = "L'email ne doit pas dépasser 120 caractères")
    private String email;

    private Long tableId;

    @Size(max = 255, message = "L'adresse ne doit pas dépasser 255 caractères")
    private String address;

    @Pattern(regexp = "^$|^\\+?[0-9 ]{8,20}$", message = "Numéro de téléphone invalide (8 à 20 chiffres)")
    private String contactPhone;

    @Size(max = 500, message = "Les instructions ne doivent pas dépasser 500 caractères")
    private String instructions;

    @Size(max = 500, message = "Les remarques ne doivent pas dépasser 500 caractères")
    private String notes;

    @Valid
    private List<Line> items = new ArrayList<>();

    /** Ligne de commande ; plat vide = ligne ignorée. */
    @Getter
    @Setter
    @NoArgsConstructor
    public static class Line {
        private Long dishId;

        @Min(value = 1, message = "Au moins 1")
        @Max(value = 50, message = "50 maximum")
        private Integer quantity = 1;
    }

    /** Complète la liste jusqu'au nombre de lignes affichées dans le formulaire. */
    public OrderForm withEmptyLines() {
        while (items.size() < LINES) {
            items.add(new Line());
        }
        return this;
    }

    public List<OrderItemRequest> filledLines() {
        return items.stream()
                .filter(line -> line.getDishId() != null && line.getQuantity() != null && line.getQuantity() > 0)
                .map(line -> new OrderItemRequest(line.getDishId(), line.getQuantity()))
                .toList();
    }

    /** Règles qui dépendent du type de commande ou du choix du client. */
    public void validate(Errors errors) {
        if (filledLines().isEmpty()) {
            errors.rejectValue("items", "empty", "Ajoutez au moins un plat.");
        }
        if (customerId == null) {
            if (blank(firstName)) {
                errors.rejectValue("firstName", "required", "Le prénom est obligatoire pour un nouveau client");
            }
            if (blank(lastName)) {
                errors.rejectValue("lastName", "required", "Le nom est obligatoire pour un nouveau client");
            }
            if (blank(phone)) {
                errors.rejectValue("phone", "required", "Le téléphone est obligatoire pour un nouveau client");
            }
        }
        if (type == OrderType.SUR_PLACE && tableId == null) {
            errors.rejectValue("tableId", "required", "Choisissez une table");
        }
        if (type == OrderType.LIVRAISON) {
            if (blank(address)) {
                errors.rejectValue("address", "required", "L'adresse de livraison est obligatoire");
            }
            if (blank(contactPhone) && (customerId != null || blank(phone))) {
                errors.rejectValue("contactPhone", "required", "Le téléphone de contact est obligatoire");
            }
        }
    }

    public OrderRequest toRequest() {
        CustomerRequest customer = customerId != null ? null
                : new CustomerRequest(firstName, lastName, blank(email) ? null : email.trim(), phone, address);
        DeliveryInfoRequest delivery = type != OrderType.LIVRAISON ? null
                : new DeliveryInfoRequest(null, address, blank(contactPhone) ? phone : contactPhone, instructions);
        return new OrderRequest(type, customerId, customer, filledLines(),
                type == OrderType.SUR_PLACE ? tableId : null, delivery, null, notes);
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }
}
