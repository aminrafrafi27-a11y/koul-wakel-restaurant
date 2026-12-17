package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.DeliveryPerson;
import com.koulwakel.restaurant.entity.enums.DeliveryPersonStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryPersonRepository extends JpaRepository<DeliveryPerson, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    List<DeliveryPerson> findAllByOrderByLastNameAscFirstNameAsc();

    /** Requête dérivée : livreurs disponibles pour une nouvelle course. */
    List<DeliveryPerson> findByAvailableTrueAndStatusOrderByLastNameAsc(DeliveryPersonStatus status);

    Optional<DeliveryPerson> findByUserUsername(String username);

    /** Fiche livreur rattachée à un compte utilisateur. */
    Optional<DeliveryPerson> findByUserId(Long userId);

    /** Fiches livreur de plusieurs comptes en une requête (liste des utilisateurs). */
    List<DeliveryPerson> findByUserIdIn(Collection<Long> userIds);
}
