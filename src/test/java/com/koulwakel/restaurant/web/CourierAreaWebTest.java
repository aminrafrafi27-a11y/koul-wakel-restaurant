package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Boutons de l'espace livreur (page « Mon compte » du compte livreur) : la commande est préparée par le
 * personnel via l'API, puis le livreur la fait avancer depuis le site, comme sur son téléphone.
 */
@DisplayName("Espace livreur : départ, livrée, problème et disponibilité depuis le site")
class CourierAreaWebTest extends IntegrationTest {

    private long courierId;

    /** Le livreur de démonstration termine ses courses en cours puis se déclare disponible. */
    @BeforeEach
    void freeCourier() throws Exception {
        courierId = ((Number) read(mvc.perform(get("/api/me").with(basic("livreur"))), "$.deliveryPersonId")).longValue();
        String active = body(mvc.perform(get("/api/me/deliveries").param("active", "true").with(basic("livreur"))));
        List<Integer> ids = com.jayway.jsonpath.JsonPath.read(active, "$.content[*].id");
        List<String> statuses = com.jayway.jsonpath.JsonPath.read(active, "$.content[*].status");
        List<String> orderStatuses = com.jayway.jsonpath.JsonPath.read(active, "$.content[*].orderStatus");
        for (int i = 0; i < ids.size(); i++) {
            String base = "/api/me/deliveries/" + ids.get(i);
            if (statuses.get(i).equals("ASSIGNEE") && !orderStatuses.get(i).equals("PRETE")) {
                mvc.perform(patch(base + "/fail").with(basic("livreur"))).andExpect(status().isOk());
                continue;
            }
            if (statuses.get(i).equals("ASSIGNEE")) {
                mvc.perform(patch(base + "/start").with(basic("livreur"))).andExpect(status().isOk());
            }
            mvc.perform(patch(base + "/complete").with(basic("livreur"))).andExpect(status().isOk());
        }
        courierButton("/livreur/disponibilite", "available", "true")
                .andExpect(flash().attribute("success", containsString("disponible")));
    }

    @Test
    @DisplayName("course complète : « Je pars » puis « Livrée » ; commande payée, livreur de nouveau disponible")
    void departThenDelivered() throws Exception {
        Run run = readyOrderAssignedTo(courierId);

        mvc.perform(get("/compte").with(loggedIn("livreur")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(run.orderNumber)))
                .andExpect(content().string(containsString("Je pars")))
                .andExpect(content().string(containsString("À encaisser")));

        courierButton("/livreur/livraisons/" + run.deliveryId + "/depart")
                .andExpect(flash().attribute("success", "Départ enregistré pour la commande " + run.orderNumber + "."));
        mvc.perform(get("/api/deliveries/" + run.deliveryId).with(basic("staff")))
                .andExpect(jsonPath("$.status").value("EN_COURS"))
                .andExpect(jsonPath("$.orderStatus").value("EN_LIVRAISON"));

        courierButton("/livreur/livraisons/" + run.deliveryId + "/livree")
                .andExpect(flash().attribute("success", "La commande " + run.orderNumber + " est livrée."));
        mvc.perform(get("/api/orders/" + run.orderId).with(basic("staff")))
                .andExpect(jsonPath("$.status").value("LIVREE"))
                .andExpect(jsonPath("$.paid").value(true))
                .andExpect(jsonPath("$.delivery.status").value("LIVREE"));
        mvc.perform(get("/api/delivery-persons/" + courierId).with(basic("staff")))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    @DisplayName("« Problème » en route : échec enregistré, commande annulée, livreur libéré")
    void problemOnTheWay() throws Exception {
        Run run = readyOrderAssignedTo(courierId);
        courierButton("/livreur/livraisons/" + run.deliveryId + "/depart");

        courierButton("/livreur/livraisons/" + run.deliveryId + "/echec", "reason", "Client absent")
                .andExpect(flash().attribute("success", containsString("Échec enregistré pour la commande " + run.orderNumber)));
        mvc.perform(get("/api/orders/" + run.orderId).with(basic("staff")))
                .andExpect(jsonPath("$.status").value("ANNULEE"))
                .andExpect(jsonPath("$.notes").value(containsString("Client absent")))
                .andExpect(jsonPath("$.delivery.status").value("ECHOUEE"));
        mvc.perform(get("/api/delivery-persons/" + courierId).with(basic("staff")))
                .andExpect(jsonPath("$.available").value(true));
    }

    @Test
    @DisplayName("commande pas encore prête : pas de bouton « Je pars », et le départ forcé est refusé")
    void cannotLeaveBeforeTheKitchen() throws Exception {
        Run run = createDeliveryOrder();
        moveOrder(run.orderId, "CONFIRMEE");
        assign(run.deliveryId, courierId);

        mvc.perform(get("/compte").with(loggedIn("livreur")))
                .andExpect(content().string(containsString("En cuisine, pas encore prête")))
                .andExpect(content().string(not(containsString("Je pars"))));
        courierButton("/livreur/livraisons/" + run.deliveryId + "/depart")
                .andExpect(flash().attributeExists("error"));
        mvc.perform(get("/api/deliveries/" + run.deliveryId).with(basic("staff")))
                .andExpect(jsonPath("$.status").value("ASSIGNEE"));

        // La cuisine termine, le livreur peut partir puis livrer
        moveOrder(run.orderId, "EN_PREPARATION");
        moveOrder(run.orderId, "PRETE");
        courierButton("/livreur/livraisons/" + run.deliveryId + "/depart").andExpect(flash().attributeExists("success"));
        courierButton("/livreur/livraisons/" + run.deliveryId + "/livree").andExpect(flash().attributeExists("success"));
    }

    @Test
    @DisplayName("la livraison d'un autre livreur ne peut pas être modifiée")
    void otherCourierDeliveryIsRefused() throws Exception {
        long otherCourier = ((Number) read(mvc.perform(get("/api/delivery-persons/available").with(basic("staff"))),
                "$[?(@.id != " + courierId + ")].id", 0)).longValue();
        Run run = readyOrderAssignedTo(otherCourier);

        courierButton("/livreur/livraisons/" + run.deliveryId + "/depart")
                .andExpect(flash().attribute("error", containsString("Livraison introuvable parmi vos livraisons")));
        mvc.perform(get("/api/deliveries/" + run.deliveryId).with(basic("staff")))
                .andExpect(jsonPath("$.status").value("ASSIGNEE"));

        // Le restaurant termine la course pour libérer l'autre livreur
        mvc.perform(patch("/api/deliveries/" + run.deliveryId + "/start").with(basic("staff"))).andExpect(status().isOk());
        mvc.perform(patch("/api/deliveries/" + run.deliveryId + "/complete").with(basic("staff"))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("disponibilité : pause puis retour ; impossible de se dire disponible pendant une course")
    void availabilityToggle() throws Exception {
        courierButton("/livreur/disponibilite", "available", "false")
                .andExpect(flash().attribute("success", "Vous êtes indiqué comme indisponible."));
        mvc.perform(get("/compte").with(loggedIn("livreur")))
                .andExpect(content().string(containsString("Je suis disponible")));
        courierButton("/livreur/disponibilite", "available", "true")
                .andExpect(flash().attribute("success", "Vous êtes disponible pour de nouvelles livraisons."));

        Run run = readyOrderAssignedTo(courierId);
        courierButton("/livreur/disponibilite", "available", "true")
                .andExpect(flash().attribute("error", containsString("a une livraison en cours")));
        courierButton("/livreur/livraisons/" + run.deliveryId + "/depart");
        courierButton("/livreur/livraisons/" + run.deliveryId + "/livree");
    }

    // ------------------------------------------------------------------ outils

    private record Run(long orderId, long deliveryId, String orderNumber) {
    }

    private org.springframework.test.web.servlet.ResultActions courierButton(String url, String... params) throws Exception {
        var request = post(url).with(loggedIn("livreur")).with(csrf());
        for (int i = 0; i < params.length; i += 2) {
            request = request.param(params[i], params[i + 1]);
        }
        return mvc.perform(request).andExpect(redirectedUrl("/compte"));
    }

    /** Commande en livraison passée par le personnel (API), payée à la livraison. */
    private Run createDeliveryOrder() throws Exception {
        long dishId = ((Number) read(mvc.perform(get("/api/dishes").param("available", "true").param("size", "1")),
                "$.content[0].id")).longValue();
        String json = """
                {"type": "LIVRAISON", "paymentMethod": "A_LA_LIVRAISON",
                 "customer": {"firstName": "Nadia", "lastName": "Livraison%s", "phone": "+216 22 100 200"},
                 "items": [{"dishId": %d, "quantity": 1}],
                 "delivery": {"address": "14 rue de Marseille, Tunis", "contactPhone": "+216 22 100 200",
                              "instructions": "2e étage"}}
                """.formatted(unique(), dishId);
        var created = mvc.perform(withJson(post("/api/orders"), json).with(basic("staff"))).andExpect(status().isCreated());
        return new Run(id(created), ((Number) read(created, "$.delivery.id")).longValue(), read(created, "$.orderNumber"));
    }

    private Run readyOrderAssignedTo(long courier) throws Exception {
        Run run = createDeliveryOrder();
        moveOrder(run.orderId, "CONFIRMEE");
        moveOrder(run.orderId, "EN_PREPARATION");
        moveOrder(run.orderId, "PRETE");
        assign(run.deliveryId, courier);
        return run;
    }

    private void moveOrder(long orderId, String status) throws Exception {
        mvc.perform(withJson(patch("/api/orders/" + orderId + "/status"), "{\"status\": \"" + status + "\"}")
                .with(basic("staff"))).andExpect(status().isOk());
    }

    private void assign(long deliveryId, long courier) throws Exception {
        mvc.perform(withJson(put("/api/deliveries/" + deliveryId + "/assign"), "{\"deliveryPersonId\": " + courier + "}")
                .with(basic("staff"))).andExpect(status().isOk());
    }

    private static <T> T read(org.springframework.test.web.servlet.ResultActions actions, String path, int index)
            throws Exception {
        List<T> values = com.jayway.jsonpath.JsonPath.read(body(actions), path);
        assertThat(values).hasSizeGreaterThan(index);
        return values.get(index);
    }
}
