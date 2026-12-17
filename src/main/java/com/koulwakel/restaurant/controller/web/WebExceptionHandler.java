package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.ModelAndView;

/**
 * Erreurs des pages du site (les API REST ont leur propre gestionnaire JSON) : une ressource introuvable
 * ou un identifiant mal formé dans l'URL affichent la page 404 du site avec un message explicite.
 */
@ControllerAdvice(basePackageClasses = WebExceptionHandler.class)
public class WebExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ModelAndView notFound(ResourceNotFoundException ex) {
        return page(ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ModelAndView badIdentifier(MethodArgumentTypeMismatchException ex) {
        return page("L'adresse demandée ne correspond à aucune page.");
    }

    private static ModelAndView page(String message) {
        ModelAndView view = new ModelAndView("error/404");
        view.addObject("message", message);
        view.setStatus(HttpStatus.NOT_FOUND);
        return view;
    }
}
