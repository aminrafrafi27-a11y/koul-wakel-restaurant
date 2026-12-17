package com.koulwakel.restaurant.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Documentation OpenAPI : Swagger UI disponible sur /swagger-ui.html.
 * Le bouton « Authorize » permet de saisir un compte (HTTP Basic) pour appeler les routes protégées.
 */
@Configuration
public class OpenApiConfig {

    private static final String BASIC_AUTH = "basicAuth";

    @Bean
    public OpenAPI restaurantOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("KOUL & WAKEL - API REST")
                        .version("1.0.0")
                        .description("""
                                API de gestion du restaurant KOUL & WAKEL : carte (catégories, plats, recettes), \
                                tables et réservations, clients, commandes, livraisons et livreurs, stock d'ingrédients, \
                                statistiques, comptes utilisateurs.

                                **Authentification** : bouton « Authorize » (HTTP Basic). Comptes de démonstration : \
                                admin / admin123, staff / staff123, livreur / livreur123, client / client123. \
                                La carte, la disponibilité des tables, la réservation en ligne et l'inscription sont publiques.

                                Erreurs au format uniforme (ApiError) : 400 validation, 401 authentification requise \
                                ou identifiants incorrects, 403 rôle insuffisant, 404 ressource introuvable, \
                                409 doublon ou règle métier non respectée.""")
                        .contact(new Contact().name("KOUL & WAKEL")))
                .components(new Components().addSecuritySchemes(BASIC_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("basic")
                        .description("Identifiant (ou email) et mot de passe d'un compte KOUL & WAKEL")))
                .addSecurityItem(new SecurityRequirement().addList(BASIC_AUTH));
    }
}
