package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Reservation;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    Optional<Reservation> findByReferenceIgnoreCase(String reference);

    boolean existsByReference(String reference);

    long countByTableId(Long tableId);

    long countByCustomerId(Long customerId);

    /** Espace client : ses réservations, les plus lointaines d'abord. */
    Page<Reservation> findByCustomerIdOrderByReservationDateDescReservationTimeDesc(Long customerId, Pageable pageable);

    /** Espace client : une réservation n'est visible que si elle lui appartient. */
    Optional<Reservation> findByIdAndCustomerId(Long id, Long customerId);

    /** Requête dérivée « Between » : réservations entre deux dates (planning). */
    List<Reservation> findByReservationDateBetweenOrderByReservationDateAscReservationTimeAsc(LocalDate from, LocalDate to);

    /** Réservations d'un jour dans certains statuts (ex. réservations actives du jour). */
    List<Reservation> findByReservationDateAndStatusInOrderByReservationTimeAsc(LocalDate date,
                                                                               Collection<ReservationStatus> statuses);

    /** Nombre de réservations non annulées sur une période. */
    long countByReservationDateBetweenAndStatusNot(LocalDate from, LocalDate to, ReservationStatus status);

    /**
     * Vrai si la table a déjà une réservation active dont l'heure de début tombe dans ]from, to[,
     * c'est-à-dire qui chevauche le créneau demandé. {@code excludeId} ignore la réservation modifiée.
     */
    @Query("""
            select count(r) > 0 from Reservation r
            where r.table.id = :tableId
              and r.reservationDate = :date
              and r.status in :activeStatuses
              and r.reservationTime > :from and r.reservationTime < :to
              and (:excludeId is null or r.id <> :excludeId)
            """)
    boolean existsOverlapping(@Param("tableId") Long tableId,
                              @Param("date") LocalDate date,
                              @Param("from") LocalTime from,
                              @Param("to") LocalTime to,
                              @Param("activeStatuses") Collection<ReservationStatus> activeStatuses,
                              @Param("excludeId") Long excludeId);

    /** Recherche multicritère : chaque filtre est facultatif (null = ignoré). */
    @Query("""
            select r from Reservation r join r.customer c join r.table t
            where (:status is null or r.status = :status)
              and (:fromDate is null or r.reservationDate >= :fromDate)
              and (:toDate is null or r.reservationDate <= :toDate)
              and (:tableId is null or t.id = :tableId)
              and (:query is null
                   or lower(r.reference) like lower(concat('%', :query, '%'))
                   or lower(concat(c.firstName, ' ', c.lastName)) like lower(concat('%', :query, '%'))
                   or c.phone like concat('%', :query, '%'))
            """)
    @EntityGraph(attributePaths = {"customer", "table"})
    Page<Reservation> search(@Param("status") ReservationStatus status,
                             @Param("fromDate") LocalDate fromDate,
                             @Param("toDate") LocalDate toDate,
                             @Param("tableId") Long tableId,
                             @Param("query") String query,
                             Pageable pageable);

    long countByStatus(ReservationStatus status);
}
