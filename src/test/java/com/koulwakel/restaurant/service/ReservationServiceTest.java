package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.table.ReservationRequest;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.Customer;
import com.koulwakel.restaurant.entity.DiningTable;
import com.koulwakel.restaurant.entity.Reservation;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.repository.DiningTableRepository;
import com.koulwakel.restaurant.repository.ReservationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import static com.koulwakel.restaurant.service.Fixtures.customer;
import static com.koulwakel.restaurant.service.Fixtures.table;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ReservationService : créneaux, attribution des tables, annulations")
class ReservationServiceTest {

    private static final LocalDate IN_THREE_DAYS = LocalDate.now().plusDays(3);
    private static final LocalTime EIGHT_PM = LocalTime.of(20, 0);

    @Mock private ReservationRepository reservationRepository;
    @Mock private DiningTableRepository tableRepository;
    @Mock private DiningTableService tableService;
    @Mock private CustomerService customerService;

    private ReservationService service;
    private Customer omar;

    @BeforeEach
    void setUp() {
        service = new ReservationService(reservationRepository, tableRepository, tableService, customerService,
                LocalTime.of(11, 0), LocalTime.of(22, 0), 2);
        omar = customer(2);
        omar.setFirstName("Omar");
        omar.setLastName("Hammami");
        omar.setEmail("omar@example.com");
    }

    private static ReservationRequest request(LocalDate date, LocalTime time, int persons, Long tableId) {
        return new ReservationRequest("Omar", "Hammami", "+216 20 300 400", "omar@example.com",
                date, time, persons, "Près de la fenêtre", tableId);
    }

    private void stubCustomer() {
        when(customerService.findOrCreate("Omar", "Hammami", "omar@example.com", "+216 20 300 400", null)).thenReturn(omar);
    }

    private Reservation existing(ReservationStatus status, LocalDateTime start) {
        Reservation reservation = Reservation.builder().id(7L).reference("RES-261206-AB12").customer(omar)
                .table(table(3, 3, 4, TableStatus.DISPONIBLE)).reservationDate(start.toLocalDate())
                .reservationTime(start.toLocalTime()).partySize(4).status(status).build();
        when(reservationRepository.findByReferenceIgnoreCase("RES-261206-AB12")).thenReturn(Optional.of(reservation));
        return reservation;
    }

    @Test
    @DisplayName("créneau avant l'ouverture : refusé")
    void slotBeforeOpeningIsRefused() {
        assertThatThrownBy(() -> service.create(request(IN_THREE_DAYS, LocalTime.of(10, 30), 2, null)))
                .isInstanceOf(BusinessException.class).hasMessage("Les réservations sont possibles de 11:00 à 22:00.");
        verifyNoInteractions(reservationRepository, customerService);
    }

    @Test
    @DisplayName("créneau déjà passé : refusé")
    void pastSlotIsRefused() {
        assertThatThrownBy(() -> service.create(request(LocalDate.now().minusDays(1), EIGHT_PM, 2, null)))
                .isInstanceOf(BusinessException.class).hasMessage("Ce créneau est déjà passé.");
    }

    @Test
    @DisplayName("sans table choisie : la première table libre adaptée est attribuée, avec une référence lisible")
    void smallestFreeTableIsAssigned() {
        stubCustomer();
        DiningTable four = table(3, 3, 4, TableStatus.DISPONIBLE);
        DiningTable six = table(8, 8, 6, TableStatus.DISPONIBLE);
        // créneau de 2 h : une réservation commençant entre 18:00 et 22:00 occuperait la table
        when(tableRepository.findAvailableTables(IN_THREE_DAYS, LocalTime.of(18, 0), LocalTime.of(22, 0), 4,
                ReservationService.ACTIVE_STATUSES)).thenReturn(List.of(four, six));
        when(reservationRepository.existsByReference(anyString())).thenReturn(false);
        when(reservationRepository.save(any(Reservation.class))).then(returnsFirstArg());

        ReservationResponse response = service.create(request(IN_THREE_DAYS, EIGHT_PM, 4, null));

        assertThat(response.tableNumber()).isEqualTo(3);
        assertThat(response.status()).isEqualTo(ReservationStatus.EN_ATTENTE);
        assertThat(response.endTime()).isEqualTo(LocalTime.of(22, 0));
        assertThat(response.reference())
                .matches("RES-" + IN_THREE_DAYS.format(DateTimeFormatter.ofPattern("yyMMdd")) + "-[A-HJ-NP-Z2-9]{4}");
        assertThat(response.customerName()).isEqualTo("Omar Hammami");
    }

    @Test
    @DisplayName("aucune table libre : message clair, rien n'est enregistré")
    void noFreeTable() {
        stubCustomer();
        when(tableRepository.findAvailableTables(any(), any(), any(), anyInt(), anyCollection())).thenReturn(List.of());

        assertThatThrownBy(() -> service.create(request(IN_THREE_DAYS, EIGHT_PM, 4, null)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Aucune table disponible pour 4 personnes");
        verify(reservationRepository, never()).save(any());
    }

    @Test
    @DisplayName("table choisie trop petite : refusée")
    void chosenTableTooSmall() {
        stubCustomer();
        when(tableService.getEntity(2L)).thenReturn(table(2, 2, 2, TableStatus.DISPONIBLE));

        assertThatThrownBy(() -> service.create(request(IN_THREE_DAYS, EIGHT_PM, 4, 2L)))
                .isInstanceOf(BusinessException.class).hasMessage("La table n°2 ne peut accueillir que 2 personnes.");
    }

    @Test
    @DisplayName("table choisie déjà réservée sur le créneau : double réservation refusée")
    void doubleBookingIsRefused() {
        stubCustomer();
        when(tableService.getEntity(3L)).thenReturn(table(3, 3, 4, TableStatus.DISPONIBLE));
        when(reservationRepository.existsOverlapping(eq(3L), eq(IN_THREE_DAYS), eq(LocalTime.of(18, 0)),
                eq(LocalTime.of(22, 0)), eq(ReservationService.ACTIVE_STATUSES), isNull())).thenReturn(true);

        assertThatThrownBy(() -> service.create(request(IN_THREE_DAYS, EIGHT_PM, 4, 3L)))
                .isInstanceOf(BusinessException.class).hasMessage("La table n°3 est déjà réservée sur ce créneau.");
    }

    @Test
    @DisplayName("table hors service : refusée")
    void outOfServiceTable() {
        stubCustomer();
        when(tableService.getEntity(3L)).thenReturn(table(3, 3, 4, TableStatus.HORS_SERVICE));

        assertThatThrownBy(() -> service.create(request(IN_THREE_DAYS, EIGHT_PM, 4, 3L)))
                .isInstanceOf(BusinessException.class).hasMessageContaining("hors service");
    }

    @Test
    @DisplayName("seule une réservation en attente se confirme, seule une confirmée se termine")
    void confirmAndCompleteFollowTheCycle() {
        Reservation reservation = Reservation.builder().id(7L).customer(omar).table(table(3, 3, 4, TableStatus.DISPONIBLE))
                .reservationDate(IN_THREE_DAYS).reservationTime(EIGHT_PM).partySize(2)
                .status(ReservationStatus.EN_ATTENTE).build();
        when(reservationRepository.findById(7L)).thenReturn(Optional.of(reservation));

        assertThatThrownBy(() -> service.complete(7L)).isInstanceOf(BusinessException.class);
        assertThat(service.confirm(7L).status()).isEqualTo(ReservationStatus.CONFIRMEE);
        assertThatThrownBy(() -> service.confirm(7L)).isInstanceOf(BusinessException.class);
        assertThat(service.complete(7L).status()).isEqualTo(ReservationStatus.TERMINEE);
        assertThatThrownBy(() -> service.cancel(7L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("ne peut plus être annulée");
    }

    @Test
    @DisplayName("annulation en ligne : l'email doit correspondre")
    void onlineCancellationChecksTheEmail() {
        Reservation reservation = existing(ReservationStatus.CONFIRMEE, IN_THREE_DAYS.atTime(EIGHT_PM));

        assertThatThrownBy(() -> service.cancelByCustomer("RES-261206-AB12", "quelquun@example.com"))
                .isInstanceOf(BusinessException.class).hasMessage("L'email ne correspond pas à cette réservation.");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMEE);
    }

    @Test
    @DisplayName("annulation en ligne : refusée à moins de 2 h du créneau")
    void onlineCancellationTooLate() {
        Reservation reservation = existing(ReservationStatus.CONFIRMEE, LocalDateTime.now().plusHours(1));

        assertThatThrownBy(() -> service.cancelByCustomer("RES-261206-AB12", "OMAR@example.com"))
                .isInstanceOf(BusinessException.class).hasMessageContaining("moins de 2 h avant le créneau");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMEE);
    }

    @Test
    @DisplayName("annulation en ligne : acceptée bien avant le créneau (email sans tenir compte de la casse)")
    void onlineCancellationAccepted() {
        Reservation reservation = existing(ReservationStatus.EN_ATTENTE, IN_THREE_DAYS.atTime(EIGHT_PM));

        ReservationResponse response = service.cancelByCustomer("RES-261206-AB12", " Omar@Example.com ");

        assertThat(response.status()).isEqualTo(ReservationStatus.ANNULEE);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.ANNULEE);
    }

    @Test
    @DisplayName("créneaux proposés : toutes les 30 minutes de 11:00 à 22:00")
    void timeSlots() {
        List<LocalTime> slots = service.timeSlots();

        assertThat(slots).hasSize(23).startsWith(LocalTime.of(11, 0)).endsWith(LocalTime.of(22, 0));
    }
}
