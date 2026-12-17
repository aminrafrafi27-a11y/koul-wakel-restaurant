package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.account.AccountResponse;
import com.koulwakel.restaurant.dto.account.ChangePasswordRequest;
import com.koulwakel.restaurant.dto.account.RegisterRequest;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "0. Compte", description = "Inscription, profil et mot de passe de l'utilisateur connecté")
@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class AccountApiController {

    private final AccountService accountService;

    @Operation(summary = "Créer un compte client (inscription)",
            description = "Public. Crée un compte CUSTOMER et sa fiche client. Si le restaurant connaît déjà cet email "
                    + "(client sans compte), la fiche est rattachée à condition que le téléphone corresponde.")
    @SecurityRequirements
    @PostMapping("/auth/register")
    public ResponseEntity<AccountResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(accountService.register(request));
    }

    @Operation(summary = "Mon profil", description = "Identité, rôles et fiches client / livreur rattachées au compte.")
    @GetMapping("/me")
    public AccountResponse me(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user) {
        return accountService.me(user.getId());
    }

    @Operation(summary = "Changer mon mot de passe", description = "Le mot de passe actuel est exigé.")
    @PutMapping("/me/password")
    public ResponseEntity<Void> changePassword(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        accountService.changePassword(user.getId(), request);
        return ResponseEntity.noContent().build();
    }
}
