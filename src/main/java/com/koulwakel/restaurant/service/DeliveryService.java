package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.dto.order.DeliveryInfoRequest;
import com.koulwakel.restaurant.entity.Delivery;
import com.koulwakel.restaurant.entity.DeliveryPerson;
import com.koulwakel.restaurant.entity.Order;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DeliveryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.Set;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Livraisons : affectation d'un livreur et suivi (départ, livrée, échec).
 * Les livraisons sont créées avec les commandes de type LIVRAISON (voir OrderService).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class DeliveryService {

    /** Statuts de commande pour lesquels un livreur peut être affecté. */
    private static final Set<OrderStatus> ASSIGNABLE_ORDER_STATUSES =
            EnumSet.of(OrderStatus.CONFIRMEE, OrderStatus.EN_PREPARATION, OrderStatus.PRETE);

    private final DeliveryRepository deliveryRepository;
    private final DeliveryPersonService deliveryPersonService;
    private final OrderService orderService;

    @Transactional(readOnly = true)
    public PageResponse<DeliveryResponse> search(DeliveryStatus status, Long deliveryPersonId, Pageable pageable) {
        return PageResponse.of(deliveryRepository.search(status, deliveryPersonId, pageable).map(DeliveryResponse::from));
    }

    @Transactional(readOnly = true)
    public DeliveryResponse findById(Long id) {
        return DeliveryResponse.from(getEntity(id));
    }

    /** Correction de l'adresse / du téléphone / des instructions avant le départ du livreur. */
    public DeliveryResponse updateInfo(Long id, DeliveryInfoRequest request) {
        Delivery delivery = getEntity(id);
        if (delivery.getStatus() != DeliveryStatus.EN_ATTENTE && delivery.getStatus() != DeliveryStatus.ASSIGNEE) {
            throw new BusinessException("Les informations ne sont plus modifiables : livraison « "
                    + delivery.getStatus().getLabel() + " ».");
        }
        if (request.contactName() != null && !request.contactName().isBlank()) {
            delivery.setContactName(request.contactName().trim());
        }
        delivery.setAddress(request.address().trim());
        delivery.setContactPhone(request.contactPhone().trim());
        delivery.setInstructions(blankToNull(request.instructions()));
        return DeliveryResponse.from(delivery);
    }

    /**
     * Affecte (ou réaffecte) un livreur. Refusé si le livreur est indisponible ou inactif,
     * ou si la commande n'est pas encore confirmée.
     */
    public DeliveryResponse assign(Long id, Long deliveryPersonId) {
        Delivery delivery = getEntity(id);
        Order order = delivery.getOrder();
        if (!ASSIGNABLE_ORDER_STATUSES.contains(order.getStatus())) {
            throw new BusinessException("Impossible d'affecter un livreur à une commande « "
                    + order.getStatus().getLabel() + " » : la commande doit être confirmée et pas encore partie.");
        }
        if (delivery.getStatus() != DeliveryStatus.EN_ATTENTE && delivery.getStatus() != DeliveryStatus.ASSIGNEE) {
            throw new BusinessException("Cette livraison est « " + delivery.getStatus().getLabel() + " ».");
        }
        DeliveryPerson current = delivery.getDeliveryPerson();
        if (current != null && current.getId().equals(deliveryPersonId)) {
            return DeliveryResponse.from(delivery);
        }
        DeliveryPerson person = deliveryPersonService.getEntity(deliveryPersonId);
        if (!person.canTakeDelivery()) {
            throw new BusinessException("Le livreur " + person.getFullName() + " n'est pas disponible ("
                    + (person.isAvailable() ? person.getStatus().getLabel() : "déjà en course ou indisponible") + ").");
        }
        if (current != null) {
            deliveryPersonService.releaseIfIdle(delivery);
        }
        delivery.setDeliveryPerson(person);
        delivery.setStatus(DeliveryStatus.ASSIGNEE);
        delivery.setAssignedAt(LocalDateTime.now());
        person.setAvailable(false);
        return DeliveryResponse.from(delivery);
    }

    /** Départ du livreur : la commande (prête) passe EN_LIVRAISON. */
    public DeliveryResponse start(Long id) {
        Delivery delivery = getEntity(id);
        if (delivery.getStatus() != DeliveryStatus.ASSIGNEE) {
            throw new BusinessException("La livraison doit être assignée à un livreur avant le départ.");
        }
        orderService.changeStatus(delivery.getOrder().getId(), OrderStatus.EN_LIVRAISON);
        return DeliveryResponse.from(delivery);
    }

    /** Livraison effectuée : la commande passe LIVREE (payée), le livreur redevient disponible. */
    public DeliveryResponse complete(Long id) {
        Delivery delivery = getEntity(id);
        if (delivery.getStatus() != DeliveryStatus.EN_COURS) {
            throw new BusinessException("Seule une livraison en cours peut être marquée comme livrée.");
        }
        orderService.changeStatus(delivery.getOrder().getId(), OrderStatus.LIVREE);
        return DeliveryResponse.from(delivery);
    }

    /** Échec de livraison : commande annulée (sans réintégration du stock), livreur libéré. */
    public DeliveryResponse fail(Long id, String reason) {
        Delivery delivery = getEntity(id);
        if (delivery.getStatus() != DeliveryStatus.ASSIGNEE && delivery.getStatus() != DeliveryStatus.EN_COURS) {
            throw new BusinessException("Seule une livraison assignée ou en cours peut être déclarée en échec.");
        }
        orderService.markDeliveryFailed(delivery.getOrder(), reason);
        return DeliveryResponse.from(delivery);
    }

    // ----------------------------------------------------------------- Espace livreur

    /** Livraisons affectées au livreur connecté (toutes, ou seulement celles en cours). */
    @Transactional(readOnly = true)
    public PageResponse<DeliveryResponse> findForCourier(Long deliveryPersonId, boolean activeOnly, Pageable pageable) {
        Page<Delivery> page = activeOnly
                ? deliveryRepository.findByDeliveryPersonIdAndStatusInOrderByOrderOrderDateDesc(deliveryPersonId,
                        DeliveryPersonService.ACTIVE_DELIVERY_STATUSES, pageable)
                : deliveryRepository.findByDeliveryPersonIdOrderByOrderOrderDateDesc(deliveryPersonId, pageable);
        return PageResponse.of(page.map(DeliveryResponse::from));
    }

    @Transactional(readOnly = true)
    public DeliveryResponse findForCourier(Long id, Long deliveryPersonId) {
        return DeliveryResponse.from(requireAssignedTo(id, deliveryPersonId));
    }

    public DeliveryResponse startForCourier(Long id, Long deliveryPersonId) {
        requireAssignedTo(id, deliveryPersonId);
        return start(id);
    }

    public DeliveryResponse completeForCourier(Long id, Long deliveryPersonId) {
        requireAssignedTo(id, deliveryPersonId);
        return complete(id);
    }

    public DeliveryResponse failForCourier(Long id, Long deliveryPersonId, String reason) {
        requireAssignedTo(id, deliveryPersonId);
        return fail(id, reason);
    }

    /** Un livreur ne voit et ne fait évoluer que les livraisons qui lui sont affectées. */
    private Delivery requireAssignedTo(Long id, Long deliveryPersonId) {
        return deliveryRepository.findByIdAndDeliveryPersonId(id, deliveryPersonId)
                .orElseThrow(() -> new ResourceNotFoundException("Livraison introuvable parmi vos livraisons (id = " + id + ")"));
    }

    Delivery getEntity(Long id) {
        return deliveryRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Livraison", id));
    }
}
