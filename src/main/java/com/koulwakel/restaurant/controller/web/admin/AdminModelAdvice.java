package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.AdminNav;
import com.koulwakel.restaurant.service.AdminNavService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.util.UriComponentsBuilder;

/** Données communes aux pages de l'administration : pastilles de la barre latérale, liens de pagination. */
@ControllerAdvice(basePackageClasses = AdminModelAdvice.class)
@RequiredArgsConstructor
public class AdminModelAdvice {

    private final AdminNavService adminNavService;

    /** Six requêtes COUNT : ce qui attend une action (commandes, réservations, livraisons, messages, stock). */
    @ModelAttribute("adminNav")
    public AdminNav adminNav() {
        return adminNavService.counters();
    }

    /**
     * Adresse de la page courante avec tous ses filtres (valeurs encodées), sans le numéro de page, terminée par
     * « page= » : les liens de pagination conservent la recherche en cours.
     */
    @ModelAttribute("pageBase")
    public String pageBase(HttpServletRequest request) {
        UriComponentsBuilder builder = UriComponentsBuilder
                .fromPath(request.getRequestURI().substring(request.getContextPath().length()));
        request.getParameterMap().forEach((name, values) -> {
            if (!name.equals("page") && !name.startsWith("_")) {
                for (String value : values) {
                    builder.queryParam(name, value);
                }
            }
        });
        String url = builder.build().encode().toUriString();
        return url + (url.contains("?") ? "&" : "?") + "page=";
    }
}
