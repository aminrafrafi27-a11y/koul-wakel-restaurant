package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Customer;
import com.koulwakel.restaurant.entity.DiningTable;
import com.koulwakel.restaurant.entity.Reservation;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@DisplayName("Repositories des réservations : chevauchements, tables libres, recherche")
class ReservationRepositoryTest {

    private static final LocalDate DAY = LocalDate.now().plusDays(5);
    private static final Set<ReservationStatus> ACTIVE = ReservationService.ACTIVE_STATUSES;

    @Autowired private TestEntityManager em;
    @Autowired private ReservationRepository reservationRepository;
    @Autowired private DiningTableRepository tableRepository;

    private Customer omar;
    private DiningTable two;
    private DiningTable four;
    private DiningTable six;
    private Reservation eightPm;

    @BeforeEach
    void setUp() {
        omar = em.persist(Customer.builder().firstName("Omar").lastName("Hammami")
                .email("omar@example.com").phone("+216 20 300 400").build());
        two = em.persist(table(1, 2, TableStatus.DISPONIBLE));
        four = em.persist(table(2, 4, TableStatus.DISPONIBLE));
        six = em.persist(table(3, 6, TableStatus.DISPONIBLE));
        em.persist(table(4, 8, TableStatus.HORS_SERVICE));
        eightPm = em.persist(reservation("RES-A", four, LocalTime.of(20, 0), ReservationStatus.CONFIRMEE));
        em.persist(reservation("RES-B", six, LocalTime.of(20, 0), ReservationStatus.ANNULEE));
        em.flush();
    }

    private static DiningTable table(int number, int capacity, TableStatus status) {
        return DiningTable.builder().number(number).capacity(capacity).location("Salle").status(status).build();
    }

    private Reservation reservation(String reference, DiningTable table, LocalTime time, ReservationStatus status) {
        return Reservation.builder().reference(reference).customer(omar).table(table).reservationDate(DAY)
                .reservationTime(time).partySize(4).status(status).build();
    }

    /**
     * Fenêtre de chevauchement d'un créneau de 2 h commençant à {@code time} (bornes exclues), plafonnée à la
     * journée comme dans ReservationService.
     */
    private boolean overlaps(DiningTable table, LocalTime time, Long excludeId) {
        LocalTime from = time.minusHours(2);
        LocalTime to = time.plusHours(2);
        if (from.isAfter(time)) from = LocalTime.MIN;
        if (to.isBefore(time)) to = LocalTime.MAX;
        return reservationRepository.existsOverlapping(table.getId(), DAY, from, to, ACTIVE, excludeId);
    }

    @Test
    @DisplayName("une réservation à 21:59 chevauche celle de 20:00, pas une réservation à 22:00")
    void overlapBoundaries() {
        assertThat(overlaps(four, LocalTime.of(18, 1), null)).isTrue();
        assertThat(overlaps(four, LocalTime.of(21, 59), null)).isTrue();
        assertThat(overlaps(four, LocalTime.of(22, 0), null)).isFalse();
        assertThat(overlaps(four, LocalTime.of(18, 0), null)).isFalse();
    }

    @Test
    @DisplayName("une réservation annulée ne bloque pas la table")
    void cancelledReservationDoesNotBlock() {
        assertThat(overlaps(six, LocalTime.of(20, 0), null)).isFalse();
    }

    @Test
    @DisplayName("en modification, la réservation elle-même est ignorée")
    void excludedReservationIsIgnored() {
        assertThat(overlaps(four, LocalTime.of(20, 30), eightPm.getId())).isFalse();
    }

    @Test
    @DisplayName("tables libres : capacité suffisante, hors service exclue, déjà réservée exclue, plus petite d'abord")
    void availableTables() {
        var at2030 = tableRepository.findAvailableTables(DAY, LocalTime.of(18, 30), LocalTime.of(22, 30), 3, ACTIVE);
        var at1200 = tableRepository.findAvailableTables(DAY, LocalTime.of(10, 0), LocalTime.of(14, 0), 3, ACTIVE);

        assertThat(at2030).extracting(DiningTable::getNumber).containsExactly(3);
        assertThat(at1200).extracting(DiningTable::getNumber).containsExactly(2, 3);
    }

    @Test
    @DisplayName("recherche multicritère : texte (nom, référence, téléphone), statut, période")
    void search() {
        var page = PageRequest.of(0, 10);

        assertThat(reservationRepository.search(null, DAY, DAY, null, "hammami", page).getTotalElements()).isEqualTo(2);
        assertThat(reservationRepository.search(ReservationStatus.CONFIRMEE, null, null, null, null, page).getContent())
                .extracting(Reservation::getReference).containsExactly("RES-A");
        assertThat(reservationRepository.search(null, null, null, null, "res-b", page).getTotalElements()).isEqualTo(1);
        assertThat(reservationRepository.search(null, DAY.plusDays(1), null, null, null, page).getTotalElements()).isZero();
    }

    @Test
    @DisplayName("capacité totale en service : tables hors service non comptées")
    void capacityInService() {
        assertThat(tableRepository.sumCapacityInService()).isEqualTo(12);
    }
}
