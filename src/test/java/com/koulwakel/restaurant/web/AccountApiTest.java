package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("API des comptes : inscription, profil, mot de passe, gestion des utilisateurs")
class AccountApiTest extends IntegrationTest {

    private static final String PASSWORD = "Jasmin2026";

    @Test
    @DisplayName("inscription : compte client créé (201) avec sa fiche, utilisable aussitôt")
    void register() throws Exception {
        String username = "yassine" + unique();
        register(username, username + "@example.com", PASSWORD, PASSWORD)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.roles", contains("CUSTOMER")))
                .andExpect(jsonPath("$.customerId").isNumber())
                .andExpect(jsonPath("$.password").doesNotExist());

        mvc.perform(get("/api/me").with(httpBasic(username, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Yassine Mejri"));
        mvc.perform(get("/api/me/orders").with(httpBasic(username, PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/orders").with(httpBasic(username, PASSWORD))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("inscription refusée : identifiant ou email déjà pris (409), mot de passe faible ou différent (400)")
    void registerErrors() throws Exception {
        String username = "salma" + unique();
        register(username, username + "@example.com", PASSWORD, PASSWORD).andExpect(status().isCreated());

        register(username.toUpperCase(), "autre" + unique() + "@example.com", PASSWORD, PASSWORD)
                .andExpect(status().isConflict());
        register("salma" + unique(), username + "@example.com", PASSWORD, PASSWORD)
                .andExpect(status().isConflict());
        register("salma" + unique(), "x" + unique() + "@example.com", "motdepasse", "motdepasse")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.password").value("Le mot de passe doit contenir au moins une lettre et un chiffre"));
        register("salma" + unique(), "y" + unique() + "@example.com", PASSWORD, PASSWORD + "x")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.passwordConfirmed").value("Les deux mots de passe ne correspondent pas"));
        register("é", "z" + unique() + "@example.com", PASSWORD, PASSWORD)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.username").exists());
    }

    @Test
    @DisplayName("changement de mot de passe : l'ancien est exigé, puis seul le nouveau fonctionne")
    void changePassword() throws Exception {
        String username = "rania" + unique();
        register(username, username + "@example.com", PASSWORD, PASSWORD).andExpect(status().isCreated());

        mvc.perform(withJson(put("/api/me/password"), """
                {"currentPassword": "faux12345", "newPassword": "Carthage2027", "confirmPassword": "Carthage2027"}
                """).with(httpBasic(username, PASSWORD)))
                .andExpect(status().isBadRequest());
        mvc.perform(withJson(put("/api/me/password"), """
                {"currentPassword": "%s", "newPassword": "Carthage2027", "confirmPassword": "Carthage2027"}
                """.formatted(PASSWORD)).with(httpBasic(username, PASSWORD)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/api/me").with(httpBasic(username, PASSWORD))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/me").with(httpBasic(username, "Carthage2027"))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("l'administrateur désactive un compte : la connexion est alors refusée")
    void adminDisablesAccount() throws Exception {
        String username = "karim" + unique();
        ResultActions created = register(username, username + "@example.com", PASSWORD, PASSWORD);
        long userId = id(created);
        int customerId = read(created, "$.customerId");

        mvc.perform(get("/api/users").param("q", username).with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].username").value(username));
        mvc.perform(withJson(put("/api/users/" + userId), """
                        {"email": "%s@example.com", "fullName": "Yassine Mejri", "roles": ["CUSTOMER"],
                         "enabled": false, "customerId": %d}""".formatted(username, customerId)).with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));
        mvc.perform(get("/api/me").with(httpBasic(username, PASSWORD))).andExpect(status().isUnauthorized());
    }

    private ResultActions register(String username, String email, String password, String confirm) throws Exception {
        return mvc.perform(withJson(post("/api/auth/register"), """
                {"firstName": "Yassine", "lastName": "Mejri", "username": "%s", "email": "%s",
                 "phone": "+216 27 333 444", "password": "%s", "confirmPassword": "%s"}
                """.formatted(username, email, password, confirm)));
    }
}
