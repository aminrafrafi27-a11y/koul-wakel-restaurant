package com.koulwakel.restaurant.security;

import com.koulwakel.restaurant.exception.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Erreurs de sécurité de l'API au même format JSON ({@link ApiError}) que les autres erreurs :
 * 401 quand il faut s'authentifier (ou que les identifiants sont faux), 403 quand le rôle ne suffit pas.
 * <p>
 * Volontairement, aucun en-tête {@code WWW-Authenticate: Basic} n'est envoyé : le navigateur n'affiche
 * donc pas sa fenêtre de connexion native et ne mémorise jamais d'identifiants Basic, ce qui garantit
 * que seules les requêtes portant explicitement un en-tête Authorization en contiennent (voir la règle CSRF
 * de {@link SecurityConfig}).
 */
@Component
@RequiredArgsConstructor
public class ApiSecurityErrorHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

    private final JsonMapper jsonMapper;

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException exception) throws IOException {
        String message;
        if (exception instanceof DisabledException) {
            message = "Ce compte est désactivé : contactez l'administrateur.";
        } else if (exception instanceof BadCredentialsException) {
            message = "Identifiant ou mot de passe incorrect.";
        } else {
            message = "Authentification requise : connectez-vous ou envoyez vos identifiants (HTTP Basic).";
        }
        write(request, response, HttpStatus.UNAUTHORIZED, message);
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException exception) throws IOException {
        String message = exception instanceof CsrfException
                ? "Jeton CSRF manquant ou invalide : rechargez la page puis réessayez."
                : "Accès refusé : votre rôle ne permet pas cette opération.";
        write(request, response, HttpStatus.FORBIDDEN, message);
    }

    private void write(HttpServletRequest request, HttpServletResponse response, HttpStatus status,
                       String message) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        ApiError body = new ApiError(LocalDateTime.now(), status.value(), status.getReasonPhrase(), message,
                request.getRequestURI(), null);
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
