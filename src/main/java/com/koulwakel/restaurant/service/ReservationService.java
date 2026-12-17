package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.table.CustomerReservationRequest;
import com.koulwakel.restaurant.dto.table.DiningTableResponse;
import com.koulwakel.restaurant.dto.table.ReservationRequest;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.Customer;
import com.koulwakel.restaurant.entity.DiningTable;
import com.koulwakel.restaurant.entity.Reservation;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DiningTableRepository;
import com.koulwakel.restaurant.repository.ReservationRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Réservations : un créneau dure {@link Reservation#DURATION_MINUTES} minutes. Deux réservations actives
 * (EN_ATTENTE ou CONFIRMEE) d'une même table ne peuvent pas se chevaucher.
 */
@Service
@Transactional
public class ReservationService {

    /** Statuts qui bloquent une table. */
    public static final Set<ReservationStatus> ACTIVE_STATUSES = EnumSet.of(ReservationStatus.EN_ATTENTE, ReservationStatus.CONFIRMEE);

    private static final DateTimeFormatter REF_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String REF_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final ReservationRepository reservationRepository;
    private final DiningTableRepository tableRepository;
    private final DiningTableService tableService;
    private final CustomerService customerService;
    private final LocalTime openingTime;
    private final LocalTime lastSlot;
    private final int cancelMinHours;
    private final SecureRandom random = new SecureRandom();

    public ReservationService(ReservationRepository reservationRepository,
                              DiningTableRepository tableRepository,
                              DiningTableService tableService,
                              CustomerService customerService,
                              @Value("${app.reservation.opening-time:11:00}") LocalTime openingTime,
                              @Value("${app.reservation.last-slot:22:00}") LocalTime lastSlot,
                              @Value("${app.reservation.cancel-min-hours:2}") int cancelMinHours) {
        this.reservationRepository = reservationRepository;
        this.tableRepository = tableRepository;
        this.tableService = tableService;
        this.customerService = customerService;
        this.openingTime = openingTime;
        this.lastSlot = lastSlot;
        this.cancelMinHours = cancelMinHours;
    }

    // ----------------------------------------------------------------- Règles exposées au site

    /** Créneaux proposés dans le formulaire de réservation : toutes les 30 minutes de l'ouverture au dernier créneau. */
    public List<LocalTime> timeSlots() {
        List<LocalTime> slots = new ArrayList<>();
        for (LocalTime t = openingTime; !t.isAfter(lastSlot); t = t.plusMinutes(30)) {
            slots.add(t);
            if (t.equals(LocalTime.of(23, 30))) {
                break;
            }
        }
        return slots;
    }

    public LocalTime getOpeningTime() {
        return openingTime;
    }

    public LocalTime getLastSlot() {
        return lastSlot;
    }

    public int getCancelMinHours() {
        return cancelMinHours;
    }

    /** Le client peut-il encore annuler lui-même cette réservation (active et au moins {@code cancelMinHours} h avant) ? */
    public boolean canCancelOnline(ReservationResponse reservation) {
        return ACTIVE_STATUSES.contains(reservation.status())
                && !LocalDateTime.now().plusHours(cancelMinHours)
                .isAfter(LocalDateTime.of(reservation.date(), reservation.time()));
    }

    // ----------------------------------------------------------------- Lecture

    @Transactional(readOnly = true)
    public PageResponse<ReservationResponse> search(ReservationStatus status, LocalDate fromDate, LocalDate toDate,
                                                    Long tableId, String query, Pageable pageable) {
        return PageResponse.of(reservationRepository.search(status, fromDate, toDate, tableId, blankToNull(query), pageable)
                .map(ReservationResponse::from));
    }

    @Transactional(readOnly = true)
    public ReservationResponse findById(Long id) {
        return ReservationResponse.from(getEntity(id));
    }

    /** Recherche par référence pour le personnel (sans contrôle d'email). */
    @Transactional(readOnly = true)
    public ReservationResponse findByReference(String reference) {
        return ReservationResponse.from(reservationRepository.findByReferenceIgnoreCase(reference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Aucune réservation avec la référence " + reference)));
    }

    /**
     * Suivi public d'une réservation : la référence seule ne suffit pas, l'email de la réservation est exigé
     * (sinon n'importe qui pourrait lire nom et téléphone en devinant une référence). Le message d'erreur ne
     * distingue pas « référence inconnue » et « email différent ».
     */
    @Transactional(readOnly = true)
    public ReservationResponse findByReference(String reference, String email) {
        return reservationRepository.findByReferenceIgnoreCase(reference.trim())
                .filter(r -> emailMatches(r, email))
                .map(ReservationResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucune réservation ne correspond à cette référence et à cet email."));
    }

    // ----------------------------------------------------------------- Espace client

    /** Réservations du client connecté uniquement. */
    @Transactional(readOnly = true)
    public PageResponse<ReservationResponse> findForCustomer(Long customerId, Pageable pageable) {
        return PageResponse.of(reservationRepository
                .findByCustomerIdOrderByReservationDateDescReservationTimeDesc(customerId, pageable)
                .map(ReservationResponse::from));
    }

    /** Réservation par un client connecté, à son nom (sa fiche client). */
    public ReservationResponse createForCustomer(Long customerId, CustomerReservationRequest request) {
        Customer customer = customerService.getEntity(customerId);
        return ReservationResponse.from(createFor(customer, request.date(), request.time(), request.partySize(),
                request.comment(), request.tableId()));
    }

    /** Annulation par le client connecté : mêmes règles que l'annulation en ligne par référence. */
    public ReservationResponse cancelForCustomer(Long id, Long customerId) {
        Reservation reservation = reservationRepository.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Réservation introuvable parmi vos réservations (id = " + id + ")"));
        cancelOnline(reservation);
        return ReservationResponse.from(reservation);
    }

    /** Planning : réservations entre deux dates (incluses), dans l'ordre chronologique. */
    @Transactional(readOnly = true)
    public List<ReservationResponse> agenda(LocalDate from, LocalDate to) {
        LocalDate start = from != null ? from : LocalDate.now();
        DateRange range = new DateRange(start, to != null ? to : start.plusDays(6));
        return reservationRepository.findByReservationDateBetweenOrderByReservationDateAscReservationTimeAsc(range.from(), range.to())
                .stream().map(ReservationResponse::from).toList();
    }

    /** Tables libres pour un créneau et un nombre de personnes (vérification de disponibilité). */
    @Transactional(readOnly = true)
    public List<DiningTableResponse> findAvailableTables(LocalDate date, LocalTime time, int partySize) {
        validateSlot(date, time);
        return availableTables(date, time, partySize).stream().map(DiningTableResponse::from).toList();
    }

    // ----------------------------------------------------------------- Écriture

    /** Réservation en ligne sans compte (ou par le personnel) : le client est retrouvé par email ou créé. */
    public ReservationResponse create(ReservationRequest request) {
        validateSlot(request.date(), request.time());
        Customer customer = customerService.findOrCreate(request.firstName(), request.lastName(),
                request.email(), request.phone(), null);
        return ReservationResponse.from(createFor(customer, request.date(), request.time(), request.partySize(),
                request.comment(), request.tableId()));
    }

    public ReservationResponse update(Long id, ReservationRequest request) {
        Reservation reservation = getEntity(id);
        requireActive(reservation, "modifiée");
        validateSlot(request.date(), request.time());
        reservation.setCustomer(customerService.findOrCreate(request.firstName(), request.lastName(),
                request.email(), request.phone(), null));
        reservation.setTable(resolveTable(request.tableId(), request.date(), request.time(), request.partySize(), id));
        reservation.setReservationDate(request.date());
        reservation.setReservationTime(request.time());
        reservation.setPartySize(request.partySize());
        reservation.setComment(blankToNull(request.comment()));
        return ReservationResponse.from(reservation);
    }

    public ReservationResponse confirm(Long id) {
        Reservation reservation = getEntity(id);
        if (reservation.getStatus() != ReservationStatus.EN_ATTENTE) {
            throw new BusinessException("Seule une réservation en attente peut être confirmée (statut actuel : "
                    + reservation.getStatus().getLabel() + ").");
        }
        reservation.setStatus(ReservationStatus.CONFIRMEE);
        return ReservationResponse.from(reservation);
    }

    /** Annulation par le personnel : possible à tout moment tant que la réservation est active. */
    public ReservationResponse cancel(Long id) {
        Reservation reservation = getEntity(id);
        requireActive(reservation, "annulée");
        reservation.setStatus(ReservationStatus.ANNULEE);
        return ReservationResponse.from(reservation);
    }

    /**
     * Annulation par le client (référence + email de la réservation) : autorisée jusqu'à
     * {@code app.reservation.cancel-min-hours} heures avant le créneau.
     */
    public ReservationResponse cancelByCustomer(String reference, String email) {
        Reservation reservation = reservationRepository.findByReferenceIgnoreCase(reference.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Aucune réservation avec la référence " + reference));
        if (!emailMatches(reservation, email)) {
            throw new BusinessException("L'email ne correspond pas à cette réservation.");
        }
        cancelOnline(reservation);
        return ReservationResponse.from(reservation);
    }

    public ReservationResponse complete(Long id) {
        Reservation reservation = getEntity(id);
        if (reservation.getStatus() != ReservationStatus.CONFIRMEE) {
            throw new BusinessException("Seule une réservation confirmée peut être marquée comme terminée.");
        }
        reservation.setStatus(ReservationStatus.TERMINEE);
        return ReservationResponse.from(reservation);
    }

    public void delete(Long id) {
        reservationRepository.delete(getEntity(id));
    }

    // ----------------------------------------------------------------- Règles

    Reservation getEntity(Long id) {
        return reservationRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réservation", id));
    }

    private void requireActive(Reservation reservation, String action) {
        if (!ACTIVE_STATUSES.contains(reservation.getStatus())) {
            throw new BusinessException("Une réservation « " + reservation.getStatus().getLabel()
                    + " » ne peut plus être " + action + ".");
        }
    }

    /** Créneau dans les horaires d'ouverture et non passé. */
    private void validateSlot(LocalDate date, LocalTime time) {
        if (time.isBefore(openingTime) || time.isAfter(lastSlot)) {
            throw new BusinessException("Les réservations sont possibles de " + openingTime + " à " + lastSlot + ".");
        }
        if (LocalDateTime.of(date, time).isBefore(LocalDateTime.now())) {
            throw new BusinessException("Ce créneau est déjà passé.");
        }
    }

    /** Création commune (en ligne, personnel, client connecté) : créneau, table, référence unique. */
    private Reservation createFor(Customer customer, LocalDate date, LocalTime time, int partySize, String comment,
                                  Long tableId) {
        validateSlot(date, time);
        DiningTable table = resolveTable(tableId, date, time, partySize, null);
        return reservationRepository.save(Reservation.builder()
                .reference(generateReference(date))
                .customer(customer)
                .table(table)
                .reservationDate(date)
                .reservationTime(time)
                .partySize(partySize)
                .comment(blankToNull(comment))
                .status(ReservationStatus.EN_ATTENTE)
                .build());
    }

    /** Annulation en ligne par le client : réservation active et au moins {@code cancelMinHours} h avant. */
    private void cancelOnline(Reservation reservation) {
        requireActive(reservation, "annulée");
        LocalDateTime start = LocalDateTime.of(reservation.getReservationDate(), reservation.getReservationTime());
        if (LocalDateTime.now().plusHours(cancelMinHours).isAfter(start)) {
            throw new BusinessException("Une réservation ne peut plus être annulée en ligne moins de " + cancelMinHours
                    + " h avant le créneau : merci de nous appeler.");
        }
        reservation.setStatus(ReservationStatus.ANNULEE);
    }

    private static boolean emailMatches(Reservation reservation, String email) {
        String customerEmail = reservation.getCustomer().getEmail();
        return customerEmail != null && email != null && customerEmail.equalsIgnoreCase(email.trim());
    }

    /** Table choisie (vérifiée) ou, à défaut, plus petite table libre adaptée au groupe. */
    private DiningTable resolveTable(Long tableId, LocalDate date, LocalTime time, int partySize,
                                     Long excludeReservationId) {
        if (tableId == null) {
            return availableTables(date, time, partySize).stream().findFirst()
                    .orElseThrow(() -> new BusinessException("Aucune table disponible pour " + persons(partySize)
                            + " le " + date.format(DISPLAY) + " à " + time
                            + ". Essayez un autre horaire."));
        }
        DiningTable table = tableService.getEntity(tableId);
        if (table.getStatus() == TableStatus.HORS_SERVICE) {
            throw new BusinessException("La table n°" + table.getNumber() + " est hors service.");
        }
        if (table.getCapacity() < partySize) {
            throw new BusinessException("La table n°" + table.getNumber() + " ne peut accueillir que "
                    + persons(table.getCapacity()) + ".");
        }
        LocalTime[] window = overlapWindow(time);
        if (reservationRepository.existsOverlapping(table.getId(), date, window[0], window[1],
                ACTIVE_STATUSES, excludeReservationId)) {
            throw new BusinessException("La table n°" + table.getNumber() + " est déjà réservée sur ce créneau.");
        }
        return table;
    }

    private List<DiningTable> availableTables(LocalDate date, LocalTime time, int partySize) {
        LocalTime[] window = overlapWindow(time);
        return tableRepository.findAvailableTables(date, window[0], window[1], partySize, ACTIVE_STATUSES);
    }

    /**
     * Deux réservations se chevauchent si leurs heures de début sont séparées de moins d'une durée de créneau.
     * Les bornes sont plafonnées à la journée (pas de passage à minuit).
     */
    private LocalTime[] overlapWindow(LocalTime time) {
        int duration = Reservation.DURATION_MINUTES;
        LocalTime from = time.minusMinutes(duration);
        LocalTime to = time.plusMinutes(duration);
        if (from.isAfter(time)) from = LocalTime.MIN;
        if (to.isBefore(time)) to = LocalTime.MAX;
        return new LocalTime[]{from, to};
    }

    private String generateReference(LocalDate date) {
        String reference;
        do {
            StringBuilder sb = new StringBuilder("RES-").append(date.format(REF_DATE)).append('-');
            for (int i = 0; i < 4; i++) {
                sb.append(REF_CHARS.charAt(random.nextInt(REF_CHARS.length())));
            }
            reference = sb.toString();
        } while (reservationRepository.existsByReference(reference));
        return reference;
    }

    private static String persons(int count) {
        return count + (count > 1 ? " personnes" : " personne");
    }
}
