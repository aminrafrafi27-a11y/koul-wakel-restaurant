package com.koulwakel.restaurant.security;

import com.koulwakel.restaurant.entity.enums.RoleName;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.ExceptionMappingAuthenticationFailureHandler;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;

import java.util.Map;
import java.util.Set;

/**
 * Sécurité de l'application : deux chaînes de filtres.
 * <ol>
 *   <li><b>API REST</b> ({@code /api/**}) : authentification HTTP Basic (Postman, Swagger, scripts) ou session
 *       du site (appels JavaScript des pages) ; erreurs 401 / 403 en JSON ; droits par rôle ci-dessous.</li>
 *   <li><b>Pages web</b> : formulaire de connexion, session, protection CSRF, pages d'erreur.</li>
 * </ol>
 * Les mots de passe sont chiffrés avec BCrypt (voir {@code PasswordConfig}) et les comptes chargés par
 * {@link AppUserDetailsService}. Toute route d'API non listée est réservée à l'administrateur.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ADMIN = RoleName.ADMIN.name();
    private static final String STAFF = RoleName.STAFF.name();
    private static final String COURIER = RoleName.DELIVERY_PERSON.name();
    private static final String CUSTOMER = RoleName.CUSTOMER.name();

    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

    public static final String LOGIN_PAGE = "/connexion";
    public static final String ACCOUNT_PAGE = "/compte";
    public static final String ADMIN_PAGE = "/admin";

    @Bean
    @Order(1)
    public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, ApiSecurityErrorHandler errorHandler)
            throws Exception {
        http
                .securityMatcher("/api/**")
                .authorizeHttpRequests(auth -> auth
                        // 1. Public : carte, disponibilités, réservation en ligne, inscription
                        .requestMatchers(HttpMethod.GET, "/api/dishes/*/ingredients").hasAnyRole(ADMIN, STAFF)
                        .requestMatchers(HttpMethod.GET, "/api/categories/**", "/api/dishes/**",
                                "/api/tables/available", "/api/reservations/reference/*").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/reservations", "/api/reservations/reference/*/cancel",
                                "/api/auth/register").permitAll()
                        // 2. Espaces personnels : chacun ne voit que ses propres données
                        .requestMatchers("/api/me/orders/**", "/api/me/reservations/**").hasRole(CUSTOMER)
                        .requestMatchers("/api/me/deliveries/**", "/api/me/availability").hasRole(COURIER)
                        .requestMatchers("/api/me", "/api/me/**").authenticated()
                        // 3. Administrateur uniquement : comptes, statistiques, suppressions
                        .requestMatchers("/api/users/**", "/api/statistics/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.DELETE, "/api/**").hasRole(ADMIN)
                        // 4. Exploitation courante : personnel et administrateur
                        .requestMatchers(HttpMethod.PATCH, "/api/dishes/*/availability", "/api/tables/*/status",
                                "/api/delivery-persons/*/availability").hasAnyRole(ADMIN, STAFF)
                        .requestMatchers(HttpMethod.GET, "/api/tables/**", "/api/ingredients/**",
                                "/api/delivery-persons/**").hasAnyRole(ADMIN, STAFF)
                        .requestMatchers("/api/reservations/**", "/api/customers/**", "/api/orders/**",
                                "/api/deliveries/**", "/api/stock-movements/**", "/api/contact-messages/**")
                        .hasAnyRole(ADMIN, STAFF)
                        // 5. Le reste (création / modification de la carte, des tables, ingrédients, livreurs)
                        .anyRequest().hasRole(ADMIN))
                .httpBasic(basic -> basic.authenticationEntryPoint(errorHandler))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(errorHandler).accessDeniedHandler(errorHandler))
                // L'API ne crée jamais de session, mais réutilise celle du site si le navigateur en a une
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.NEVER))
                .requestCache(cache -> cache.disable())
                .csrf(csrf -> csrf.requireCsrfProtectionMatcher(SecurityConfig::isBrowserSessionWrite));
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain webSecurityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/uploads/**", "/favicon.ico", "/error")
                        .permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs", "/v3/api-docs/**")
                        .permitAll()
                        // Espace d'administration : jamais accessible aux clients ni aux livreurs
                        .requestMatchers("/admin/statistiques/**", "/admin/utilisateurs/**").hasRole(ADMIN)
                        .requestMatchers("/admin/**").hasAnyRole(ADMIN, STAFF)
                        .requestMatchers("/livreur/**").hasRole(COURIER)
                        // Commande en ligne et suivi de ses commandes / réservations : comptes clients
                        .requestMatchers("/commande/**", ACCOUNT_PAGE + "/commandes/**", ACCOUNT_PAGE + "/reservations/**",
                                ACCOUNT_PAGE + "/profil").hasRole(CUSTOMER)
                        .requestMatchers(ACCOUNT_PAGE + "/**").authenticated()
                        // Site public : accueil, carte, panier, réservation et suivi, livraison, à propos, contact,
                        // connexion, inscription
                        .anyRequest().permitAll())
                .formLogin(form -> form
                        .loginPage(LOGIN_PAGE)
                        .loginProcessingUrl(LOGIN_PAGE)
                        .successHandler(loginSuccessHandler())
                        .failureHandler(loginFailureHandler()))
                .logout(logout -> logout
                        .logoutUrl("/deconnexion")
                        .logoutSuccessUrl(LOGIN_PAGE + "?logout")
                        .deleteCookies("JSESSIONID"));
        return http.build();
    }

    /**
     * Après connexion : retour à la page protégée demandée s'il y en a une ; sinon le personnel arrive sur le
     * tableau de bord, les clients et les livreurs sur leur espace.
     */
    private SavedRequestAwareAuthenticationSuccessHandler loginSuccessHandler() {
        return new SavedRequestAwareAuthenticationSuccessHandler() {
            @Override
            protected String determineTargetUrl(HttpServletRequest request, HttpServletResponse response,
                                                Authentication authentication) {
                boolean staff = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority)
                        .anyMatch(a -> a.equals("ROLE_" + ADMIN) || a.equals("ROLE_" + STAFF));
                return staff ? ADMIN_PAGE : ACCOUNT_PAGE;
            }
        };
    }

    /** Compte désactivé et identifiants incorrects affichent des messages différents. */
    private ExceptionMappingAuthenticationFailureHandler loginFailureHandler() {
        ExceptionMappingAuthenticationFailureHandler handler = new ExceptionMappingAuthenticationFailureHandler();
        handler.setDefaultFailureUrl(LOGIN_PAGE + "?error");
        handler.setExceptionMappings(Map.of(DisabledException.class.getName(), LOGIN_PAGE + "?disabled"));
        return handler;
    }

    /**
     * Protection CSRF de l'API : exigée pour une requête d'écriture envoyée par un navigateur avec le cookie de
     * session du site (seul identifiant qu'un site tiers pourrait faire envoyer à l'insu de l'utilisateur).
     * Les clients HTTP Basic (Postman, Swagger « Authorize », scripts) envoient un en-tête Authorization
     * explicite, qu'une page tierce ne peut pas forger : ils n'ont pas besoin de jeton.
     */
    static boolean isBrowserSessionWrite(HttpServletRequest request) {
        return !SAFE_METHODS.contains(request.getMethod())
                && request.getHeader(HttpHeaders.AUTHORIZATION) == null
                && request.getRequestedSessionId() != null;
    }
}
