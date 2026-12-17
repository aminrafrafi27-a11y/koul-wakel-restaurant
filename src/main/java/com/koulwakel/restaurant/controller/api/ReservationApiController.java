package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.table.ReservationRequest;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "2. Réservations")
@RestController
@RequestMapping("/api/reservations")
@RequiredArgsConstructor
public class ReservationApiController {

    private final ReservationService reservationService;

    @Operation(summary = "Rechercher des réservations",
            description = "Filtres facultatifs : statut, période, table, texte (référence, nom ou téléphone du client).")
    @GetMapping
    public PageResponse<ReservationResponse> search(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long tableId,
            @RequestParam(required = false) String q,
            @ParameterObject @PageableDefault(size = 20, sort = {"reservationDate", "reservationTime"},
                    direction = Sort.Direction.DESC) Pageable pageable) {
        return reservationService.search(status, from, to, tableId, q, pageable);
    }

    @Operation(summary = "Planning des réservations entre deux dates",
            description = "Par défaut : aujourd'hui et les 6 jours suivants.")
    @GetMapping("/agenda")
    public List<ReservationResponse> agenda(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return reservationService.agenda(from, to);
    }

    @Operation(summary = "Consulter une réservation")
    @GetMapping("/{id}")
    public ReservationResponse findById(@PathVariable Long id) {
        return reservationService.findById(id);
    }

    @Operation(summary = "Suivre une réservation par sa référence",
            description = "Public : l'email de la réservation est exigé. Personnel connecté : email facultatif.")
    @GetMapping("/reference/{reference}")
    public ReservationResponse findByReference(@PathVariable String reference,
                                               @RequestParam(required = false) String email,
                                               @Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user) {
        if (user != null && user.isStaffMember()) {
            return reservationService.findByReference(reference);
        }
        if (email == null || email.isBlank()) {
            throw new InvalidRequestException("Indiquez l'email utilisé pour la réservation (paramètre email).");
        }
        return reservationService.findByReference(reference, email);
    }

    @Operation(summary = "Créer une réservation",
            description = "Vérifie les horaires et la disponibilité ; sans tableId, la plus petite table libre adaptée est attribuée.")
    @PostMapping
    public ResponseEntity<ReservationResponse> create(@Valid @RequestBody ReservationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reservationService.create(request));
    }

    @Operation(summary = "Modifier une réservation (en attente ou confirmée)")
    @PutMapping("/{id}")
    public ReservationResponse update(@PathVariable Long id, @Valid @RequestBody ReservationRequest request) {
        return reservationService.update(id, request);
    }

    @Operation(summary = "Confirmer une réservation en attente")
    @PatchMapping("/{id}/confirm")
    public ReservationResponse confirm(@PathVariable Long id) {
        return reservationService.confirm(id);
    }

    @Operation(summary = "Annuler une réservation (personnel)")
    @PatchMapping("/{id}/cancel")
    public ReservationResponse cancel(@PathVariable Long id) {
        return reservationService.cancel(id);
    }

    @Operation(summary = "Marquer une réservation confirmée comme terminée")
    @PatchMapping("/{id}/complete")
    public ReservationResponse complete(@PathVariable Long id) {
        return reservationService.complete(id);
    }

    @Operation(summary = "Annulation par le client",
            description = "Référence + email de la réservation ; refusée moins de 2 h avant le créneau.")
    @PostMapping("/reference/{reference}/cancel")
    public ReservationResponse cancelByCustomer(@PathVariable String reference, @RequestParam String email) {
        return reservationService.cancelByCustomer(reference, email);
    }

    @Operation(summary = "Supprimer une réservation")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        reservationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
