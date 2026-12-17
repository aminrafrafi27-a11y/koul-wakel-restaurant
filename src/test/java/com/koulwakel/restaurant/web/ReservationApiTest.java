package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("API des réservations : réservation en ligne, suivi par référence, confirmation, annulation, règles")
class ReservationApiTest extends IntegrationTest {

    /** Jour sans réservation de démonstration (les données de départ couvrent les 7 prochains jours). */
    private static final LocalDate DAY = LocalDate.now().plusDays(40);

    @Test
    @DisplayName("parcours public : table libre, réservation 201, suivi avec l'email, confirmation, annulation en ligne")
    void publicBookingCycle() throws Exception {
        mvc.perform(get("/api/tables/available").param("date", DAY.toString()).param("time", "19:30").param("partySize", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())))
                .andExpect(jsonPath("$[*].capacity", everyItem(greaterThanOrEqualTo(4))));

        String email = "ines" + unique() + "@example.com";
        ResultActions created = book(email, "19:30", 4, null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reference").value(matchesPattern("RES-[A-Z0-9-]+")))
                .andExpect(jsonPath("$.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.endTime").value("21:30:00"))
                .andExpect(jsonPath("$.tableNumber").value(greaterThan(0)));
        long id = id(created);
        String reference = read(created, "$.reference");
        int tableId = read(created, "$.tableId");

        mvc.perform(get("/api/reservations/reference/" + reference)).andExpect(status().isBadRequest());
        mvc.perform(get("/api/reservations/reference/" + reference).param("email", "autre@example.com"))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/reservations/reference/" + reference.toLowerCase()).param("email", email.toUpperCase()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));

        mvc.perform(patch("/api/reservations/" + id + "/confirm")).andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/reservations/" + id + "/confirm").with(basic("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONFIRMEE"));
        mvc.perform(patch("/api/reservations/" + id + "/confirm").with(basic("staff"))).andExpect(status().isConflict());
        mvc.perform(get("/api/tables/available").param("date", DAY.toString()).param("time", "20:00").param("partySize", "1"))
                .andExpect(jsonPath("$[*].id", not(hasItem(tableId))));

        mvc.perform(post("/api/reservations/reference/" + reference + "/cancel").param("email", "autre@example.com"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/reservations/reference/" + reference + "/cancel").param("email", email))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ANNULEE"));
        mvc.perform(get("/api/tables/available").param("date", DAY.toString()).param("time", "20:00").param("partySize", "1"))
                .andExpect(jsonPath("$[*].id", hasItem(tableId)));
    }

    @Test
    @DisplayName("règles : horaires d'ouverture, table trop petite, table déjà prise, champs invalides")
    void bookingRules() throws Exception {
        book("a" + unique() + "@example.com", "10:00", 2, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Les réservations sont possibles de 11:00 à 22:00."));

        String tables = body(mvc.perform(get("/api/tables").with(basic("staff"))));
        List<Integer> twoSeaters = com.jayway.jsonpath.JsonPath.read(tables, "$[?(@.capacity == 2 && @.status != 'HORS_SERVICE')].id");
        int small = twoSeaters.get(0);
        book("b" + unique() + "@example.com", "13:00", 6, (long) small)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("ne peut accueillir que")));

        book("c" + unique() + "@example.com", "12:00", 2, (long) small).andExpect(status().isCreated());
        book("d" + unique() + "@example.com", "13:30", 2, (long) small)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("déjà réservée sur ce créneau")));
        book("e" + unique() + "@example.com", "14:00", 2, (long) small).andExpect(status().isCreated());

        mvc.perform(withJson(post("/api/reservations"), """
                {"firstName": "", "lastName": "Ayed", "phone": "123", "email": "pas-un-email",
                 "date": "%s", "time": "20:00", "partySize": 0}""".formatted(LocalDate.now().minusDays(1))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.phone").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists())
                .andExpect(jsonPath("$.fieldErrors.date").value("La date ne peut pas être passée"))
                .andExpect(jsonPath("$.fieldErrors.partySize").value("Au moins 1 personne"));
    }

    @Test
    @DisplayName("un client connecté retrouve ses réservations dans son espace")
    void customerSeesOwnReservations() throws Exception {
        long id = id(mvc.perform(withJson(post("/api/me/reservations"),
                        "{\"date\": \"" + DAY.plusDays(1) + "\", \"time\": \"12:30\", \"partySize\": 2}").with(basic("client")))
                .andExpect(status().isCreated()));
        mvc.perform(get("/api/me/reservations").with(basic("client")))
                .andExpect(jsonPath("$.content[*].id", hasItem((int) id)));
        mvc.perform(patch("/api/me/reservations/" + id + "/cancel").with(basic("client")))
                .andExpect(jsonPath("$.status").value("ANNULEE"));
    }

    private ResultActions book(String email, String time, int partySize, Long tableId) throws Exception {
        return mvc.perform(withJson(post("/api/reservations"), """
                {"firstName": "Inès", "lastName": "Chaabane", "phone": "+216 26 111 222", "email": "%s",
                 "date": "%s", "time": "%s", "partySize": %d, "tableId": %s}
                """.formatted(email, DAY, time, partySize, tableId)));
    }
}
