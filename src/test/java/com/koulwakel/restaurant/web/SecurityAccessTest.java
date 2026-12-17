package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("Sécurité : droits de chaque rôle sur l'API et sur les pages")
class SecurityAccessTest extends IntegrationTest {

    @ParameterizedTest(name = "{0} {1} par « {2} » → {3}")
    @CsvSource({
            // Site public : carte et disponibilités sans compte
            "GET,    /api/categories,                     anonyme, 200",
            "GET,    /api/dishes?q=pizza,                 anonyme, 200",
            "GET,    /api/dishes/featured,                anonyme, 200",
            // Exploitation : personnel et administrateur uniquement
            "GET,    /api/orders,                         anonyme, 401",
            "GET,    /api/orders,                         client,  403",
            "GET,    /api/orders,                         livreur, 403",
            "GET,    /api/orders,                         staff,   200",
            "GET,    /api/orders,                         admin,   200",
            "GET,    /api/ingredients,                    client,  403",
            "GET,    /api/ingredients,                    staff,   200",
            "GET,    /api/reservations,                   staff,   200",
            "GET,    /api/deliveries,                     staff,   200",
            "GET,    /api/customers,                      livreur, 403",
            "GET,    /api/dishes/1/ingredients,           anonyme, 401",
            "GET,    /api/dishes/1/ingredients,           staff,   200",
            // Administrateur uniquement : statistiques, comptes, suppressions, carte
            "GET,    /api/statistics/summary,             staff,   403",
            "GET,    /api/statistics/summary,             admin,   200",
            "GET,    /api/users,                          staff,   403",
            "GET,    /api/users,                          admin,   200",
            "DELETE, /api/categories/999999,              staff,   403",
            "DELETE, /api/categories/999999,              admin,   404",
            "DELETE, /api/orders/999999,                  staff,   403",
            "POST,   /api/categories,                     staff,   403",
            "POST,   /api/categories,                     admin,   400",
            // Espaces personnels
            "GET,    /api/me,                             anonyme, 401",
            "GET,    /api/me,                             livreur, 200",
            "GET,    /api/me/orders,                      client,  200",
            "GET,    /api/me/orders,                      staff,   403",
            "GET,    /api/me/reservations,                livreur, 403",
            "GET,    /api/me/deliveries,                  livreur, 200",
            "GET,    /api/me/deliveries,                  client,  403",
    })
    @DisplayName("matrice des droits de l'API (HTTP Basic)")
    void apiAccessMatrix(String method, String url, String user, int expected) throws Exception {
        MockHttpServletRequestBuilder request = request(HttpMethod.valueOf(method), url);
        if (method.equals("POST")) {
            request = withJson(request, "{}");
        }
        if (!user.equals("anonyme")) {
            request = request.with(basic(user));
        }
        mvc.perform(request).andExpect(status().is(expected));
    }

    @Test
    @DisplayName("refus de l'API en JSON, sans fenêtre de connexion du navigateur")
    void apiRefusalsAreJson() throws Exception {
        mvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(get("/api/orders").with(basic("client")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("Accès refusé")));
        mvc.perform(get("/api/orders").with(httpBasic("admin", "mauvais-mot-de-passe")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest(name = "{0} par « {1} » → {2}")
    @CsvSource({
            "/admin,                    staff,   200",
            "/admin,                    admin,   200",
            "/admin,                    client,  403",
            "/admin,                    livreur, 403",
            "/admin/commandes,          staff,   200",
            "/admin/stock,              staff,   200",
            "/admin/statistiques,       staff,   403",
            "/admin/statistiques,       admin,   200",
            "/admin/utilisateurs,       staff,   403",
            "/admin/utilisateurs,       admin,   200",
            "/compte,                   livreur, 200",
            "/compte/commandes,         client,  200",
            "/compte/commandes,         staff,   403",
            "/compte/reservations,      livreur, 403",
    })
    @DisplayName("matrice des droits des pages (utilisateur connecté)")
    void pageAccessMatrix(String url, String user, int expected) throws Exception {
        mvc.perform(get(url).with(loggedIn(user))).andExpect(status().is(expected));
    }

    @Test
    @DisplayName("page protégée sans connexion : redirection vers la connexion")
    void anonymousIsSentToLogin() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/connexion"));
    }

    @ParameterizedTest(name = "boutons du livreur utilisés par « {0} » → {1}")
    @CsvSource({"client, 403", "staff, 403", "admin, 403"})
    @DisplayName("les boutons de l'espace livreur sont réservés aux livreurs")
    void courierButtonsAreForCouriersOnly(String user, int expected) throws Exception {
        mvc.perform(post("/livreur/disponibilite").param("available", "false").with(loggedIn(user)).with(csrf()))
                .andExpect(status().is(expected));
    }

    @Test
    @DisplayName("connexion par formulaire : le personnel arrive sur /admin, le client sur /compte")
    void loginRedirectsByRole() throws Exception {
        mvc.perform(formLogin("/connexion").user("staff").password("staff123"))
                .andExpect(redirectedUrl("/admin"));
        mvc.perform(formLogin("/connexion").user("client").password("client123"))
                .andExpect(redirectedUrl("/compte"));
        mvc.perform(formLogin("/connexion").user("client").password("faux"))
                .andExpect(redirectedUrlPattern("/connexion?*"));
    }

    @Test
    @DisplayName("formulaire du site sans jeton CSRF : refusé")
    void csrfIsRequiredOnSiteForms() throws Exception {
        mvc.perform(post("/livreur/disponibilite").param("available", "false").with(loggedIn("livreur")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/livreur/disponibilite").param("available", "false").with(loggedIn("livreur")).with(csrf()))
                .andExpect(redirectedUrl("/compte"));
    }
}
