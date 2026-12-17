package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.security.AppUserDetails;
import com.koulwakel.restaurant.service.AccountService;
import com.koulwakel.restaurant.service.OrderService;
import com.koulwakel.restaurant.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * Espace client : historique et suivi de ses commandes, ses réservations, annulations selon les règles
 * (commande encore en attente ; réservation au moins N heures avant). Données toujours filtrées sur le client.
 */
@Controller
@RequestMapping("/compte")
@RequiredArgsConstructor
public class CustomerAreaController {

    private static final int PAGE_SIZE = 10;

    private final AccountService accountService;
    private final OrderService orderService;
    private final ReservationService reservationService;

    @GetMapping("/commandes")
    public String orders(@AuthenticationPrincipal AppUserDetails user, @RequestParam(defaultValue = "0") int page,
                         Model model) {
        PageResponse<OrderResponse> orders = orderService.findForCustomer(customerId(user),
                PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        model.addAttribute("orders", orders);
        return "account/orders";
    }

    @GetMapping("/commandes/{id}")
    public String order(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id, Model model) {
        OrderResponse order = orderService.findForCustomer(id, customerId(user));
        model.addAttribute("order", order);
        model.addAttribute("steps", OrderStatus.progressFor(order.type()));
        model.addAttribute("finalLabel", OrderStatus.finalLabelFor(order.type()));
        model.addAttribute("currentStep", OrderStatus.progressFor(order.type()).indexOf(order.status()));
        return "account/order-detail";
    }

    @PostMapping("/commandes/{id}/annuler")
    public String cancelOrder(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                              RedirectAttributes redirect) {
        try {
            OrderResponse order = orderService.cancelForCustomer(id, customerId(user));
            redirect.addFlashAttribute("success", "La commande " + order.orderNumber() + " a été annulée.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/compte/commandes/" + id;
    }

    @GetMapping("/reservations")
    public String reservations(@AuthenticationPrincipal AppUserDetails user, @RequestParam(defaultValue = "0") int page,
                               Model model) {
        PageResponse<ReservationResponse> reservations = reservationService.findForCustomer(customerId(user),
                PageRequest.of(Math.max(page, 0), PAGE_SIZE));
        Set<Long> cancellable = reservations.content().stream()
                .filter(reservationService::canCancelOnline)
                .map(ReservationResponse::id)
                .collect(Collectors.toSet());
        model.addAttribute("reservations", reservations);
        model.addAttribute("cancellable", cancellable);
        model.addAttribute("cancelMinHours", reservationService.getCancelMinHours());
        return "account/reservations";
    }

    @PostMapping("/reservations/{id}/annuler")
    public String cancelReservation(@AuthenticationPrincipal AppUserDetails user, @PathVariable Long id,
                                    RedirectAttributes redirect) {
        try {
            ReservationResponse reservation = reservationService.cancelForCustomer(id, customerId(user));
            redirect.addFlashAttribute("success", "La réservation " + reservation.reference() + " a été annulée.");
        } catch (BusinessException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/compte/reservations";
    }

    private Long customerId(AppUserDetails user) {
        return accountService.requireCustomerId(user.getId());
    }
}
