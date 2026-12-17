package com.koulwakel.restaurant.web;

import com.jayway.jsonpath.JsonPath;
import com.koulwakel.restaurant.security.AppUserDetailsService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * Base des tests d'intégration : application complète (sécurité, services, JPA) sur H2 avec les données de
 * démonstration. Toutes les classes filles partagent le même contexte Spring, démarré une seule fois.
 * Chaque test crée ses propres données (noms uniques) : l'ordre d'exécution n'a pas d'importance.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(IntegrationTest.Utf8Responses.class)
public abstract class IntegrationTest {

    /** Comptes créés par DataInitializer (voir le README, « Comptes de démonstration »). */
    private static final Map<String, String> DEMO_PASSWORDS = Map.of(
            "admin", "admin123", "staff", "staff123", "livreur", "livreur123", "client", "client123");

    private static final AtomicInteger SEQUENCE = new AtomicInteger();

    @Autowired protected MockMvc mvc;
    @Autowired private AppUserDetailsService userDetailsService;

    /** Appel de l'API authentifié en HTTP Basic avec un compte de démonstration (comme Swagger ou Postman). */
    protected static RequestPostProcessor basic(String username) {
        return httpBasic(username, DEMO_PASSWORDS.get(username));
    }

    /** Page du site ouverte par un utilisateur déjà connecté (session), chargé depuis la base. */
    protected RequestPostProcessor loggedIn(String username) {
        return user(userDetailsService.loadUserByUsername(username));
    }

    /** Suffixe unique pour les noms, emails, numéros... créés par un test. */
    protected static String unique() {
        return String.valueOf(System.nanoTime() % 1_000_000 * 100 + SEQUENCE.incrementAndGet() % 100);
    }

    protected static MockHttpServletRequestBuilder withJson(MockHttpServletRequestBuilder request, String json) {
        return request.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    protected static String body(ResultActions actions) throws Exception {
        return actions.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    protected static <T> T read(ResultActions actions, String path) throws Exception {
        return JsonPath.read(body(actions), path);
    }

    protected static <T> T read(MvcResult result, String path) throws Exception {
        return JsonPath.read(result.getResponse().getContentAsString(StandardCharsets.UTF_8), path);
    }

    /** Identifiant d'une ressource renvoyée en JSON. */
    protected static long id(ResultActions actions) throws Exception {
        return ((Number) read(actions, "$.id")).longValue();
    }

    /** Réponses lues en UTF-8 (messages d'erreur accentués). */
    @TestConfiguration
    static class Utf8Responses {
        @Bean
        MockMvcBuilderCustomizer utf8Responses() {
            return builder -> builder.defaultResponseCharacterEncoding(StandardCharsets.UTF_8);
        }
    }
}
