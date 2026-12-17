package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.admin.AdminNav;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.repository.ContactMessageRepository;
import com.koulwakel.restaurant.repository.DeliveryRepository;
import com.koulwakel.restaurant.repository.IngredientRepository;
import com.koulwakel.restaurant.repository.OrderRepository;
import com.koulwakel.restaurant.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;

/** Compteurs de la barre latérale de l'administration (six requêtes COUNT, sans chargement d'entités). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminNavService {

    private final OrderRepository orderRepository;
    private final ReservationRepository reservationRepository;
    private final DeliveryRepository deliveryRepository;
    private final ContactMessageRepository contactMessageRepository;
    private final IngredientRepository ingredientRepository;

    public AdminNav counters() {
        return new AdminNav(
                orderRepository.countByStatus(OrderStatus.EN_ATTENTE),
                orderRepository.countByStatusNotIn(EnumSet.of(OrderStatus.LIVREE, OrderStatus.ANNULEE)),
                reservationRepository.countByStatus(ReservationStatus.EN_ATTENTE),
                deliveryRepository.countByStatus(DeliveryStatus.EN_ATTENTE),
                contactMessageRepository.countByHandledFalse(),
                ingredientRepository.countLowStock());
    }
}
