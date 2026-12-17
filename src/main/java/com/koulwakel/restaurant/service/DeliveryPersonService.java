package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonRequest;
import com.koulwakel.restaurant.dto.delivery.DeliveryPersonResponse;
import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.entity.Delivery;
import com.koulwakel.restaurant.entity.DeliveryPerson;
import com.koulwakel.restaurant.entity.enums.DeliveryPersonStatus;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DeliveryPersonRepository;
import com.koulwakel.restaurant.repository.DeliveryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional
public class DeliveryPersonService {

    /** Livraisons en cours pour un livreur. */
    public static final Set<DeliveryStatus> ACTIVE_DELIVERY_STATUSES = EnumSet.of(DeliveryStatus.ASSIGNEE, DeliveryStatus.EN_COURS);

    private final DeliveryPersonRepository deliveryPersonRepository;
    private final DeliveryRepository deliveryRepository;

    @Transactional(readOnly = true)
    public List<DeliveryPersonResponse> findAll() {
        return deliveryPersonRepository.findAllByOrderByLastNameAscFirstNameAsc().stream()
                .map(DeliveryPersonResponse::from).toList();
    }

    /** Livreurs actifs et disponibles : seuls ceux-ci peuvent recevoir une livraison. */
    @Transactional(readOnly = true)
    public List<DeliveryPersonResponse> findAvailable() {
        return deliveryPersonRepository.findByAvailableTrueAndStatusOrderByLastNameAsc(DeliveryPersonStatus.ACTIF).stream()
                .map(DeliveryPersonResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DeliveryPersonResponse findById(Long id) {
        return DeliveryPersonResponse.from(getEntity(id));
    }

    /** Historique des livraisons d'un livreur. */
    @Transactional(readOnly = true)
    public PageResponse<DeliveryResponse> findDeliveries(Long id, Pageable pageable) {
        getEntity(id);
        return PageResponse.of(deliveryRepository.findByDeliveryPersonIdOrderByOrderOrderDateDesc(id, pageable)
                .map(DeliveryResponse::from));
    }

    public DeliveryPersonResponse create(DeliveryPersonRequest request) {
        String email = request.email().trim().toLowerCase();
        if (deliveryPersonRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un livreur avec l'email " + email + " existe déjà.");
        }
        DeliveryPerson person = new DeliveryPerson();
        person.setStatus(DeliveryPersonStatus.ACTIF);
        apply(person, request);
        return DeliveryPersonResponse.from(deliveryPersonRepository.save(person));
    }

    public DeliveryPersonResponse update(Long id, DeliveryPersonRequest request) {
        DeliveryPerson person = getEntity(id);
        String email = request.email().trim().toLowerCase();
        if (deliveryPersonRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateResourceException("Un livreur avec l'email " + email + " existe déjà.");
        }
        if (request.status() != null && request.status() != DeliveryPersonStatus.ACTIF && hasActiveDeliveries(id)) {
            throw new BusinessException("Le livreur " + person.getFullName()
                    + " a une livraison en cours : terminez-la ou réaffectez-la avant de changer son statut.");
        }
        apply(person, request);
        return DeliveryPersonResponse.from(person);
    }

    public DeliveryPersonResponse updateAvailability(Long id, boolean available) {
        DeliveryPerson person = getEntity(id);
        if (available && person.getStatus() != DeliveryPersonStatus.ACTIF) {
            throw new BusinessException("Un livreur « " + person.getStatus().getLabel() + " » ne peut pas être disponible.");
        }
        if (available && hasActiveDeliveries(id)) {
            throw new BusinessException("Le livreur " + person.getFullName()
                    + " a une livraison en cours : il redeviendra disponible une fois la course terminée.");
        }
        person.setAvailable(available);
        return DeliveryPersonResponse.from(person);
    }

    /** Un livreur ayant un historique de livraisons est conservé : on le passe INACTIF. */
    public void delete(Long id) {
        DeliveryPerson person = getEntity(id);
        long deliveries = deliveryRepository.countByDeliveryPersonId(id);
        if (deliveries > 0) {
            throw new BusinessException("Le livreur " + person.getFullName() + " a effectué " + deliveries
                    + (deliveries > 1 ? " livraisons" : " livraison") + " : passez-le « Inactif » pour conserver l'historique.");
        }
        if (person.getUser() != null) {
            throw new BusinessException("Ce livreur possède un compte utilisateur : supprimez d'abord le compte.");
        }
        deliveryPersonRepository.delete(person);
    }

    /** Rend le livreur de nouveau disponible s'il n'a plus aucune autre livraison active. */
    public void releaseIfIdle(Delivery delivery) {
        DeliveryPerson person = delivery.getDeliveryPerson();
        if (person == null || person.getStatus() != DeliveryPersonStatus.ACTIF) {
            return;
        }
        boolean otherActive = deliveryRepository.existsByDeliveryPersonIdAndStatusInAndIdNot(
                person.getId(), ACTIVE_DELIVERY_STATUSES, delivery.getId());
        if (!otherActive) {
            person.setAvailable(true);
        }
    }

    DeliveryPerson getEntity(Long id) {
        return deliveryPersonRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Livreur", id));
    }

    private boolean hasActiveDeliveries(Long id) {
        return deliveryRepository.existsByDeliveryPersonIdAndStatusIn(id, ACTIVE_DELIVERY_STATUSES);
    }

    private void apply(DeliveryPerson person, DeliveryPersonRequest request) {
        person.setFirstName(request.firstName().trim());
        person.setLastName(request.lastName().trim());
        person.setPhone(request.phone().trim());
        person.setEmail(request.email().trim().toLowerCase());
        if (request.status() != null) {
            person.setStatus(request.status());
        }
        person.setAvailable(request.available() && person.getStatus() == DeliveryPersonStatus.ACTIF);
    }
}
