package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.function.Supplier;

/**
 * Outils communs aux contrôleurs de l'administration : exécution d'une action avec message de succès ou d'erreur,
 * adresse de retour sûre après une action lancée depuis une liste filtrée.
 */
final class AdminSupport {

    static final int PAGE_SIZE = 15;

    private AdminSupport() {
    }

    /**
     * Exécute une action déclenchée par un bouton. L'action renvoie le message de succès ; une règle métier
     * non respectée (commande déjà partie, livreur indisponible...) devient un message d'erreur sur la page suivante.
     */
    static boolean attempt(RedirectAttributes redirect, Supplier<String> action) {
        try {
            redirect.addFlashAttribute("success", action.get());
            return true;
        } catch (BusinessException | InvalidRequestException | DuplicateResourceException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return false;
        }
    }

    /** Enregistre un formulaire ; une règle métier non respectée s'affiche en tête du formulaire. */
    static boolean save(BindingResult result, Runnable action) {
        if (result.hasErrors()) {
            return false;
        }
        try {
            action.run();
            return true;
        } catch (BusinessException | InvalidRequestException | DuplicateResourceException | ResourceNotFoundException e) {
            result.reject("business", e.getMessage());
            return false;
        }
    }

    /** Retour vers la liste d'origine (avec ses filtres) ; seules les adresses de l'administration sont acceptées. */
    static String back(String back, String fallback) {
        boolean safe = back != null && back.startsWith("/admin") && !back.contains("//") && !back.contains("\\")
                && !back.contains("\r") && !back.contains("\n");
        return "redirect:" + (safe ? back : fallback);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    static String plural(long count, String singular, String plural) {
        return count + " " + (count > 1 ? plural : singular);
    }
}
