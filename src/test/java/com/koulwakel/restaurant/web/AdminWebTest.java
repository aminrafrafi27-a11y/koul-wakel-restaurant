package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Espace de gestion (/admin) : pages, formulaires et messages")
class AdminWebTest extends IntegrationTest {

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {
            "/admin", "/admin/commandes", "/admin/commandes/historique", "/admin/commandes/nouvelle",
            "/admin/reservations", "/admin/reservations/nouvelle", "/admin/tables", "/admin/carte/plats",
            "/admin/carte/plats/nouveau", "/admin/carte/categories", "/admin/stock", "/admin/stock/mouvements",
            "/admin/livraisons", "/admin/livreurs", "/admin/clients", "/admin/messages", "/admin/statistiques",
            "/admin/utilisateurs", "/admin/utilisateurs/nouveau"
    })
    @DisplayName("chaque page de gestion s'affiche pour l'administrateur")
    void everyPageRenders(String url) throws Exception {
        mvc.perform(get(url).with(loggedIn("admin")))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"));
    }

    @Test
    @DisplayName("tableau de bord et statistiques : chiffres et graphiques présents")
    void dashboardAndStatistics() throws Exception {
        mvc.perform(get("/admin").with(loggedIn("staff")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Chiffre d'affaires du jour")));
        mvc.perform(get("/admin/statistiques").param("from", "2026-01-01").param("to", "2026-12-31").with(loggedIn("admin")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<canvas")));
    }

    @Test
    @DisplayName("formulaire de catégorie : ajout avec message, champ vide signalé, réservé à l'administrateur")
    void categoryForm() throws Exception {
        String name = "Bricks " + unique();
        mvc.perform(post("/admin/carte/categories/nouvelle").param("name", name).param("displayOrder", "12")
                        .with(loggedIn("admin")).with(csrf()))
                .andExpect(redirectedUrl("/admin/carte/categories"))
                .andExpect(flash().attribute("success", "Catégorie « " + name + " » ajoutée."));
        mvc.perform(get("/admin/carte/categories").with(loggedIn("admin")))
                .andExpect(content().string(containsString(name)));

        mvc.perform(post("/admin/carte/categories/nouvelle").param("name", " ").with(loggedIn("admin")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Le nom est obligatoire")));
        mvc.perform(post("/admin/carte/categories/nouvelle").param("name", name).with(loggedIn("admin")).with(csrf()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("existe déjà")));
        mvc.perform(post("/admin/carte/categories/nouvelle").param("name", "Autre " + unique())
                        .with(loggedIn("staff")).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("formulaire de contact du site, puis le personnel marque le message comme traité")
    void contactMessageHandled() throws Exception {
        String email = "mouna" + unique() + "@example.com";
        mvc.perform(post("/contact").param("fullName", "Mouna Ferchichi").param("email", email)
                        .param("subject", "Allergies et régimes alimentaires")
                        .param("message", "Bonjour, vos bricks contiennent-elles des arachides ?").with(csrf()))
                .andExpect(redirectedUrl("/contact"))
                .andExpect(flash().attribute("success", containsString("Merci Mouna")));
        java.util.List<Integer> ids = com.jayway.jsonpath.JsonPath.read(body(mvc.perform(get("/api/contact-messages")
                .param("handled", "false").with(basic("staff")))), "$.content[?(@.email == '" + email + "')].id");
        long id = ids.get(0);

        mvc.perform(post("/admin/messages/" + id + "/traite").param("handled", "true")
                        .with(loggedIn("staff")).with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("success"));
        mvc.perform(get("/api/contact-messages/" + id).with(basic("staff")))
                .andExpect(jsonPath("$.handled").value(true));
    }
}
