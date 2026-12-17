package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.table.DiningTableRequest;
import com.koulwakel.restaurant.dto.table.DiningTableResponse;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.service.DiningTableService;
import com.koulwakel.restaurant.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Tag(name = "2. Tables")
@RestController
@RequestMapping("/api/tables")
@RequiredArgsConstructor
public class DiningTableApiController {

    private final DiningTableService tableService;
    private final ReservationService reservationService;

    @Operation(summary = "Lister les tables (filtre de statut facultatif)")
    @GetMapping
    public List<DiningTableResponse> findAll(@RequestParam(required = false) TableStatus status) {
        return tableService.findAll(status);
    }

    @Operation(summary = "Tables disponibles pour un créneau",
            description = "Tables assez grandes et sans réservation active qui chevauche le créneau (2 h).")
    @GetMapping("/available")
    public List<DiningTableResponse> available(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time,
            @RequestParam @Min(1) @Max(20) int partySize) {
        return reservationService.findAvailableTables(date, time, partySize);
    }

    @Operation(summary = "Consulter une table")
    @GetMapping("/{id}")
    public DiningTableResponse findById(@PathVariable Long id) {
        return tableService.findById(id);
    }

    @Operation(summary = "Créer une table")
    @PostMapping
    public ResponseEntity<DiningTableResponse> create(@Valid @RequestBody DiningTableRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(tableService.create(request));
    }

    @Operation(summary = "Modifier une table")
    @PutMapping("/{id}")
    public DiningTableResponse update(@PathVariable Long id, @Valid @RequestBody DiningTableRequest request) {
        return tableService.update(id, request);
    }

    @Operation(summary = "Changer le statut d'une table (DISPONIBLE, OCCUPEE, HORS_SERVICE)")
    @PatchMapping("/{id}/status")
    public DiningTableResponse updateStatus(@PathVariable Long id, @RequestParam TableStatus status) {
        return tableService.updateStatus(id, status);
    }

    @Operation(summary = "Supprimer une table", description = "Refusé (409) si la table a un historique de réservations ou de commandes.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        tableService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
