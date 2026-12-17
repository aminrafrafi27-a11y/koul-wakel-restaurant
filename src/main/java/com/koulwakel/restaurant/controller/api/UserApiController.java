package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.user.PasswordResetRequest;
import com.koulwakel.restaurant.dto.user.UserCreateRequest;
import com.koulwakel.restaurant.dto.user.UserResponse;
import com.koulwakel.restaurant.dto.user.UserUpdateRequest;
import com.koulwakel.restaurant.entity.enums.RoleName;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.UserAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@Tag(name = "9. Utilisateurs", description = "Gestion des comptes et des rôles (administrateur)")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserApiController {

    private final UserAdminService userAdminService;

    @Operation(summary = "Rechercher des comptes", description = "Texte (identifiant, email, nom), rôle et état facultatifs.")
    @GetMapping
    public PageResponse<UserResponse> search(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) RoleName role,
                                             @RequestParam(required = false) Boolean enabled,
                                             @ParameterObject @PageableDefault(size = 20, sort = "username") Pageable pageable) {
        return userAdminService.search(q, role, enabled, pageable);
    }

    @Operation(summary = "Consulter un compte")
    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id) {
        return userAdminService.findById(id);
    }

    @Operation(summary = "Créer un compte",
            description = "CUSTOMER exige customerId (fiche client), DELIVERY_PERSON exige deliveryPersonId (fiche livreur).")
    @PostMapping
    public ResponseEntity<UserResponse> create(@Valid @RequestBody UserCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(userAdminService.create(request));
    }

    @Operation(summary = "Modifier un compte (email, nom, rôles, activation, rattachements)",
            description = "Refusé s'il s'agit de se désactiver soi-même ou de retirer le dernier administrateur actif.")
    @PutMapping("/{id}")
    public UserResponse update(@PathVariable Long id, @Valid @RequestBody UserUpdateRequest request,
                               @Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails currentUser) {
        return userAdminService.update(id, request, currentUser.getId());
    }

    @Operation(summary = "Réinitialiser le mot de passe d'un compte")
    @PatchMapping("/{id}/password")
    public ResponseEntity<Void> resetPassword(@PathVariable Long id, @Valid @RequestBody PasswordResetRequest request) {
        userAdminService.resetPassword(id, request);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Supprimer un compte", description = "Les fiches client / livreur et leur historique sont conservés.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id,
                                       @Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails currentUser) {
        userAdminService.delete(id, currentUser.getId());
        return ResponseEntity.noContent().build();
    }
}
