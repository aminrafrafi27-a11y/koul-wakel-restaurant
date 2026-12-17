package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.account.RegisterRequest;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.service.AccountService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Pages de connexion et d'inscription. La vérification des identifiants (POST /connexion) et la
 * déconnexion (POST /deconnexion) sont assurées par Spring Security (voir SecurityConfig).
 */
@Controller
@RequiredArgsConstructor
public class AuthController {

    private final AccountService accountService;

    @GetMapping("/connexion")
    public String login(Authentication authentication) {
        return authentication != null ? "redirect:/compte" : "auth/login";
    }

    @GetMapping("/inscription")
    public String registerForm(Authentication authentication, Model model) {
        if (authentication != null) {
            return "redirect:/compte";
        }
        model.addAttribute("form", new RegisterRequest());
        return "auth/register";
    }

    @PostMapping("/inscription")
    public String register(@Valid @ModelAttribute("form") RegisterRequest form, BindingResult result,
                           RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return "auth/register";
        }
        try {
            accountService.register(form);
        } catch (DuplicateResourceException | BusinessException | InvalidRequestException e) {
            result.reject("registration", e.getMessage());
            return "auth/register";
        }
        redirect.addFlashAttribute("registeredUsername", form.getUsername().trim());
        return "redirect:/connexion?registered";
    }
}
