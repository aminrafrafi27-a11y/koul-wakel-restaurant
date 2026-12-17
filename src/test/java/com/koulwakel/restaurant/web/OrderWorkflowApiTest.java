package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Cycle de vie complet d'une commande par l'API, avec un plat et un ingrédient créés pour le test :
 * on connaît ainsi exactement le stock attendu après chaque étape.
 */
@DisplayName("API des commandes : création, cycle de vie, stock, livraison, espace client")
class OrderWorkflowApiTest extends IntegrationTest {

    private static final String TODAY = LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd"));

    private long ingredientId;
    private long dishId;

    /** Ingrédient à 10 kg et plat à 20 DT qui en consomme 0,250 kg par portion. */
    @BeforeEach
    void dishWithRecipe() throws Exception {
        ingredientId = id(mvc.perform(withJson(post("/api/ingredients"), """
                {"name": "Merguez %s", "unit": "KG", "minimumThreshold": 1, "unitPrice": 28, "initialQuantity": 10}
                """.formatted(unique())).with(basic("admin"))).andExpect(status().isCreated()));
        long category = id(mvc.perform(withJson(post("/api/categories"), "{\"name\": \"Grill " + unique() + "\"}")
                .with(basic("admin"))));
        dishId = id(mvc.perform(withJson(post("/api/dishes"), """
                {"name": "Assiette merguez %s", "available": true, "price": 20, "preparationTime": 15, "categoryId": %d}
                """.formatted(unique(), category)).with(basic("admin"))));
        mvc.perform(withJson(put("/api/dishes/" + dishId + "/ingredients"),
                        "[{\"ingredientId\": " + ingredientId + ", \"quantity\": 0.250}]").with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].quantity").value(0.25));
    }

    @Test
    @DisplayName("livraison : numéro du jour, total avec frais, stock déduit à la confirmation, livrée et payée")
    void deliveryLifecycle() throws Exception {
        ResultActions created = mvc.perform(withJson(post("/api/orders"), """
                {"type": "LIVRAISON", "paymentMethod": "A_LA_LIVRAISON",
                 "customer": {"firstName": "Amine", "lastName": "Gharbi", "phone": "+216 98 765 432"},
                 "items": [{"dishId": %d, "quantity": 2}, {"dishId": %d, "quantity": 1}],
                 "delivery": {"address": "5 avenue Habib Bourguiba, La Marsa", "contactPhone": "+216 98 765 432"}}
                """.formatted(dishId, dishId)).with(basic("staff")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.orderNumber").value(matchesPattern("CMD-" + TODAY + "-\\d{3}")))
                .andExpect(jsonPath("$.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].quantity").value(3))
                .andExpect(jsonPath("$.totalAmount").value(65.0))   // 3 × 20 + 5 de frais de livraison
                .andExpect(jsonPath("$.delivery.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.stockDeducted").value(false));
        long orderId = id(created);
        long deliveryId = ((Number) read(created, "$.delivery.id")).longValue();
        expectStock("10.000");

        changeStatus(orderId, "CONFIRMEE").andExpect(jsonPath("$.stockDeducted").value(true));
        expectStock("9.250");
        changeStatus(orderId, "EN_PREPARATION");
        changeStatus(orderId, "LIVREE").andExpect(status().isConflict());
        changeStatus(orderId, "PRETE").andExpect(jsonPath("$.nextStatuses", hasItem("EN_LIVRAISON")));

        mvc.perform(patch("/api/deliveries/" + deliveryId + "/start").with(basic("staff")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("assignée")));
        long courier = ((Number) read(mvc.perform(get("/api/delivery-persons/available").with(basic("staff"))), "$[0].id"))
                .longValue();
        mvc.perform(withJson(put("/api/deliveries/" + deliveryId + "/assign"), "{\"deliveryPersonId\": " + courier + "}")
                        .with(basic("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ASSIGNEE"));
        mvc.perform(get("/api/delivery-persons/available").with(basic("staff")))
                .andExpect(jsonPath("$[*].id", not(hasItem((int) courier))));

        mvc.perform(patch("/api/deliveries/" + deliveryId + "/start").with(basic("staff")))
                .andExpect(jsonPath("$.status").value("EN_COURS"));
        mvc.perform(patch("/api/deliveries/" + deliveryId + "/complete").with(basic("staff")))
                .andExpect(jsonPath("$.status").value("LIVREE"))
                .andExpect(jsonPath("$.deliveredAt").isNotEmpty());
        mvc.perform(get("/api/orders/" + orderId).with(basic("staff")))
                .andExpect(jsonPath("$.status").value("LIVREE"))
                .andExpect(jsonPath("$.paid").value(true));
        mvc.perform(get("/api/delivery-persons/available").with(basic("staff")))
                .andExpect(jsonPath("$[*].id", hasItem((int) courier)));
        expectStock("9.250");

        changeStatus(orderId, "ANNULEE").andExpect(status().isConflict());
        mvc.perform(delete("/api/orders/" + orderId).with(basic("admin")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("annulez-la avant de la supprimer")));
    }

    @Test
    @DisplayName("annulation après confirmation : stock réintégré ; une commande annulée peut être supprimée")
    void cancellationRestoresStock() throws Exception {
        long orderId = id(takeaway(4).andExpect(jsonPath("$.totalAmount").value(80.0)));
        changeStatus(orderId, "CONFIRMEE");
        expectStock("9.000");

        changeStatus(orderId, "ANNULEE").andExpect(jsonPath("$.stockDeducted").value(false));
        expectStock("10.000");
        mvc.perform(delete("/api/orders/" + orderId).with(basic("staff"))).andExpect(status().isForbidden());
        mvc.perform(delete("/api/orders/" + orderId).with(basic("admin"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/orders/" + orderId).with(basic("staff"))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("stock insuffisant : confirmation refusée avec le détail, rien n'est déduit")
    void insufficientStock() throws Exception {
        long orderId = id(takeaway(50));   // 50 × 0,250 = 12,5 kg pour 10 kg en stock

        changeStatus(orderId, "CONFIRMEE")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("Merguez")));
        expectStock("10.000");
        mvc.perform(get("/api/orders/" + orderId).with(basic("staff"))).andExpect(jsonPath("$.status").value("EN_ATTENTE"));
    }

    @Test
    @DisplayName("requêtes invalides : panier vide, adresse manquante, paiement incompatible, plat inconnu ou indisponible")
    void invalidOrders() throws Exception {
        mvc.perform(withJson(post("/api/orders"), """
                {"type": "A_EMPORTER", "paymentMethod": "SUR_PLACE", "items": [],
                 "customer": {"firstName": "Lina", "lastName": "Haddad", "phone": "+216 21 000 111"}}
                """).with(basic("staff")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.items").value("La commande doit contenir au moins un plat"));
        mvc.perform(withJson(post("/api/orders"), """
                {"type": "LIVRAISON", "paymentMethod": "A_LA_LIVRAISON", "items": [{"dishId": %d, "quantity": 1}],
                 "customer": {"firstName": "Lina", "lastName": "Haddad", "phone": "+216 21 000 111"}}
                """.formatted(dishId)).with(basic("staff")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("L'adresse et le téléphone de livraison sont obligatoires."));
        mvc.perform(withJson(post("/api/orders"), """
                {"type": "A_EMPORTER", "paymentMethod": "A_LA_LIVRAISON", "items": [{"dishId": %d, "quantity": 1}],
                 "customer": {"firstName": "Lina", "lastName": "Haddad", "phone": "+216 21 000 111"}}
                """.formatted(dishId)).with(basic("staff")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(startsWith("Mode de paiement incompatible")));
        mvc.perform(withJson(post("/api/orders"), """
                {"type": "A_EMPORTER", "paymentMethod": "SUR_PLACE", "items": [{"dishId": 999999, "quantity": 1}],
                 "customer": {"firstName": "Lina", "lastName": "Haddad", "phone": "+216 21 000 111"}}
                """).with(basic("staff")))
                .andExpect(status().isNotFound());

        mvc.perform(patch("/api/dishes/" + dishId + "/availability").param("available", "false").with(basic("staff")));
        takeaway(1).andExpect(status().isConflict()).andExpect(jsonPath("$.message").value(containsString("disponible")));
    }

    @Test
    @DisplayName("espace client : il commande, suit et annule sa commande ; celles des autres lui sont invisibles")
    void customerSpace() throws Exception {
        long mine = id(mvc.perform(withJson(post("/api/me/orders"), """
                {"type": "A_EMPORTER", "items": [{"dishId": %d, "quantity": 1}], "notes": "Sans harissa"}
                """.formatted(dishId)).with(basic("client")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.paymentMethod").value("SUR_PLACE"))
                .andExpect(jsonPath("$.customerName").isNotEmpty()));
        mvc.perform(get("/api/me/orders").with(basic("client")))
                .andExpect(jsonPath("$.content[*].id", hasItem((int) mine)));

        long someoneElse = id(takeaway(1));
        mvc.perform(get("/api/me/orders/" + someoneElse).with(basic("client"))).andExpect(status().isNotFound());
        mvc.perform(patch("/api/me/orders/" + someoneElse + "/cancel").with(basic("client"))).andExpect(status().isNotFound());

        mvc.perform(patch("/api/me/orders/" + mine + "/cancel").with(basic("client")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANNULEE"));
        mvc.perform(patch("/api/me/orders/" + mine + "/cancel").with(basic("client"))).andExpect(status().isConflict());
    }

    // ------------------------------------------------------------------ outils

    private ResultActions takeaway(int quantity) throws Exception {
        return mvc.perform(withJson(post("/api/orders"), """
                {"type": "A_EMPORTER", "paymentMethod": "SUR_PLACE",
                 "customer": {"firstName": "Hatem", "lastName": "Jlassi", "phone": "+216 23 456 789"},
                 "items": [{"dishId": %d, "quantity": %d}]}
                """.formatted(dishId, quantity)).with(basic("staff")));
    }

    private ResultActions changeStatus(long orderId, String status) throws Exception {
        return mvc.perform(withJson(patch("/api/orders/" + orderId + "/status"), "{\"status\": \"" + status + "\"}")
                .with(basic("staff")));
    }

    private void expectStock(String quantity) throws Exception {
        mvc.perform(get("/api/ingredients/" + ingredientId).with(basic("staff")))
                .andExpect(jsonPath("$.quantityInStock").value(Double.parseDouble(quantity)));
    }
}
