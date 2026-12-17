package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.order.CustomerOrderRequest;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.dto.table.CustomerReservationRequest;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import com.koulwakel.restaurant.service.OrderService;
import com.koulwakel.restaurant.service.ReservationService;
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

/** Espace client (rôle CUSTOMER) : le client ne voit et ne modifie que ses propres commandes et réservations. */
@Tag(name = "7. Espace client", description = "Commandes et réservations du client connecté (rôle CUSTOMER)")
@RestController
@RequestMapping("/api/me")
@RequiredArgsConstructor
public class CustomerSpaceApiController {

    private final AccountService accountService;
    private final OrderService orderService;
    private final ReservationService reservationService;

    @Operation(summary = "Mes commandes", description = "Les plus récentes d'abord.")
    @GetMapping("/orders")
    public PageResponse<OrderResponse> myOrders(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                                @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return orderService.findForCustomer(customerId(user), pageable);
    }

    @Operation(summary = "Détail d'une de mes commandes", description = "404 si la commande appartient à un autre client.")
    @GetMapping("/orders/{id}")
    public OrderResponse myOrder(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                 @PathVariable Long id) {
        return orderService.findForCustomer(id, customerId(user));
    }

    @Operation(summary = "Passer une commande", description = "Sur place (table), à emporter ou en livraison (adresse). "
            + "Paiement simulé : sur place ou à la livraison.")
    @PostMapping("/orders")
    public ResponseEntity<OrderResponse> order(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                               @Valid @RequestBody CustomerOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(orderService.createForCustomer(customerId(user), request));
    }

    @Operation(summary = "Annuler une de mes commandes", description = "Possible tant que le restaurant ne l'a pas confirmée.")
    @PatchMapping("/orders/{id}/cancel")
    public OrderResponse cancelOrder(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                     @PathVariable Long id) {
        return orderService.cancelForCustomer(id, customerId(user));
    }

    @Operation(summary = "Mes réservations", description = "Les plus lointaines d'abord.")
    @GetMapping("/reservations")
    public PageResponse<ReservationResponse> myReservations(
            @Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
            @ParameterObject @PageableDefault(size = 10) Pageable pageable) {
        return reservationService.findForCustomer(customerId(user), pageable);
    }

    @Operation(summary = "Réserver une table", description = "À mon nom ; sans tableId, la plus petite table libre adaptée.")
    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> reserve(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                                       @Valid @RequestBody CustomerReservationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.createForCustomer(customerId(user), request));
    }

    @Operation(summary = "Annuler une de mes réservations", description = "Jusqu'à 2 h avant le créneau.")
    @PatchMapping("/reservations/{id}/cancel")
    public ReservationResponse cancelReservation(@Parameter(hidden = true) @AuthenticationPrincipal AppUserDetails user,
                                                 @PathVariable Long id) {
        return reservationService.cancelForCustomer(id, customerId(user));
    }

    private Long customerId(AppUserDetails user) {
        return accountService.requireCustomerId(user.getId());
    }
}
