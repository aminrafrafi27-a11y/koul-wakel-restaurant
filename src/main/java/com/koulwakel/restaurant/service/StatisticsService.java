package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.dto.stats.*;
import com.koulwakel.restaurant.dto.stock.IngredientResponse;
import com.koulwakel.restaurant.dto.table.ReservationResponse;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.repository.*;
import com.koulwakel.restaurant.repository.projection.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Statistiques de ventes, toutes calculées par des requêtes d'agrégation sur la base.
 * <p>
 * Convention : une « vente » est une commande LIVREE (livrée, servie ou remise, donc payée).
 * Le chiffre d'affaires des commandes inclut les frais de livraison ; celui des plats et catégories non.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class StatisticsService {

    private static final OrderStatus SOLD = OrderStatus.LIVREE;
    private static final Set<OrderStatus> FINAL_STATUSES = EnumSet.of(OrderStatus.LIVREE, OrderStatus.ANNULEE);
    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("dd/MM");
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM yyyy", Locale.FRENCH);
    private static final int MAX_LIMIT = 50;

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final ReservationRepository reservationRepository;
    private final CustomerRepository customerRepository;
    private final IngredientRepository ingredientRepository;
    private final DeliveryRepository deliveryRepository;
    private final StockMovementRepository movementRepository;

    // ----------------------------------------------------------------- Indicateurs

    /** Indicateurs clés d'une période et évolution par rapport à la période précédente. */
    public PeriodSummaryResponse summary(DateRange range) {
        BigDecimal revenue = revenue(range);
        long delivered = orderRepository.countInPeriod(SOLD, range.start(), range.end());
        long total = orderRepository.countInPeriod(null, range.start(), range.end());
        long cancelled = orderRepository.countInPeriod(OrderStatus.ANNULEE, range.start(), range.end());
        long reservations = reservationRepository.countByReservationDateBetweenAndStatusNot(
                range.from(), range.to(), ReservationStatus.ANNULEE);
        long newCustomers = customerRepository.countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(range.start(), range.end());
        BigDecimal previous = revenue(range.previous());
        return new PeriodSummaryResponse(range.from(), range.to(), revenue, delivered, total, cancelled,
                average(revenue, delivered), reservations, newCustomers, previous, growth(revenue, previous));
    }

    // ----------------------------------------------------------------- Évolution des ventes

    /** CA journalier : un point par jour de la période, y compris les jours sans vente (valeur 0). */
    public List<SalesPointResponse> dailySales(DateRange range) {
        Map<LocalDate, PeriodSalesRow> rows = orderRepository.salesByDay(SOLD, range.start(), range.end()).stream()
                .collect(Collectors.toMap(r -> LocalDate.of(r.year(), r.month(), r.day()), Function.identity()));
        List<SalesPointResponse> points = new ArrayList<>();
        for (LocalDate day = range.from(); !day.isAfter(range.to()); day = day.plusDays(1)) {
            PeriodSalesRow row = rows.get(day);
            points.add(point(day.toString(), day.format(DAY_LABEL), row));
        }
        return points;
    }

    /** CA mensuel : un point par mois touché par la période. */
    public List<SalesPointResponse> monthlySales(DateRange range) {
        Map<YearMonth, PeriodSalesRow> rows = orderRepository.salesByMonth(SOLD, range.start(), range.end()).stream()
                .collect(Collectors.toMap(r -> YearMonth.of(r.year(), r.month()), Function.identity()));
        List<SalesPointResponse> points = new ArrayList<>();
        for (YearMonth month = YearMonth.from(range.from()); !month.isAfter(YearMonth.from(range.to())); month = month.plusMonths(1)) {
            points.add(point(month.toString(), month.format(MONTH_LABEL), rows.get(month)));
        }
        return points;
    }

    /** CA annuel sur tout l'historique (années sans vente comprises entre la première et la dernière). */
    public List<SalesPointResponse> yearlySales() {
        List<PeriodSalesRow> rows = orderRepository.salesByYear(SOLD);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Integer, PeriodSalesRow> byYear = rows.stream().collect(Collectors.toMap(PeriodSalesRow::year, Function.identity()));
        List<SalesPointResponse> points = new ArrayList<>();
        for (int year = rows.get(0).year(); year <= rows.get(rows.size() - 1).year(); year++) {
            points.add(point(String.valueOf(year), String.valueOf(year), byYear.get(year)));
        }
        return points;
    }

    /** Heures d'affluence (requête SQL native). */
    public List<HourlySalesResponse> hourlySales(DateRange range) {
        return orderRepository.salesByHourNative(range.start(), range.end()).stream()
                .map(v -> new HourlySalesResponse(v.getHourOfDay(), String.format("%02dh", v.getHourOfDay()),
                        v.getOrderCount(), money(v.getRevenue())))
                .toList();
    }

    public List<TypeSalesResponse> salesByType(DateRange range) {
        List<TypeSalesRow> rows = orderRepository.salesByType(SOLD, range.start(), range.end());
        BigDecimal total = rows.stream().map(TypeSalesRow::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return rows.stream()
                .map(r -> new TypeSalesResponse(r.type(), r.type().getLabel(), r.orderCount(), money(r.revenue()),
                        percent(r.revenue(), total)))
                .toList();
    }

    /** Répartition des commandes par statut (tous les statuts sont listés, même à 0). */
    public List<StatusCountResponse> ordersByStatus(DateRange range) {
        Map<OrderStatus, Long> counts = orderRepository.countByStatusInPeriod(range.start(), range.end()).stream()
                .collect(Collectors.toMap(StatusCountRow::status, StatusCountRow::count));
        return Arrays.stream(OrderStatus.values())
                .map(s -> new StatusCountResponse(s, s.getLabel(), counts.getOrDefault(s, 0L)))
                .toList();
    }

    // ----------------------------------------------------------------- Classements

    /** Plats les plus vendus (quantités) sur la période. */
    public List<TopDishResponse> topDishes(DateRange range, int limit) {
        List<DishSalesRow> rows = orderItemRepository.findTopDishes(SOLD, range.start(), range.end(),
                PageRequest.of(0, checkLimit(limit)));
        List<TopDishResponse> result = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            DishSalesRow r = rows.get(i);
            result.add(new TopDishResponse(i + 1, r.dishId(), r.name(), r.imageUrl(), r.categoryName(),
                    r.quantitySold(), money(r.revenue())));
        }
        return result;
    }

    /** Catégories les plus populaires et part de chacune dans le CA des plats. */
    public List<CategorySalesResponse> categorySales(DateRange range) {
        List<CategorySalesRow> rows = orderItemRepository.salesByCategory(SOLD, range.start(), range.end());
        BigDecimal total = rows.stream().map(CategorySalesRow::revenue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return rows.stream()
                .map(r -> new CategorySalesResponse(r.categoryId(), r.name(), r.quantitySold(), money(r.revenue()),
                        percent(r.revenue(), total)))
                .toList();
    }

    /** Nombre de commandes par client (hors annulées), clients les plus fidèles d'abord. */
    public List<CustomerRankingResponse> topCustomers(DateRange range, int limit) {
        List<CustomerOrdersRow> rows = orderRepository.ordersPerCustomer(OrderStatus.ANNULEE, range.start(), range.end(),
                PageRequest.of(0, checkLimit(limit)));
        List<CustomerRankingResponse> result = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            CustomerOrdersRow r = rows.get(i);
            result.add(new CustomerRankingResponse(i + 1, r.customerId(), r.firstName() + " " + r.lastName(),
                    r.orderCount(), money(r.totalSpent()), average(r.totalSpent(), r.orderCount())));
        }
        return result;
    }

    /** Activité des livreurs et taux de réussite. */
    public List<CourierStatsResponse> courierStats(DateRange range) {
        return deliveryRepository.courierStats(range.start(), range.end()).stream()
                .map(r -> {
                    long finished = r.delivered() + r.failed();
                    Double rate = finished == 0 ? null : round1(100.0 * r.delivered() / finished);
                    return new CourierStatsResponse(r.deliveryPersonId(), r.firstName() + " " + r.lastName(),
                            r.deliveries(), r.delivered(), r.failed(), rate);
                })
                .toList();
    }

    /** Ingrédients les plus consommés (en coût) par les commandes de la période. */
    public List<IngredientConsumptionResponse> ingredientConsumption(DateRange range, int limit) {
        return movementRepository.consumptionByIngredient(range.start(), range.end(), PageRequest.of(0, checkLimit(limit)))
                .stream()
                .map(r -> new IngredientConsumptionResponse(r.ingredientId(), r.name(), r.unit().getLabel(),
                        r.quantity().setScale(3, RoundingMode.HALF_UP), money(r.cost())))
                .toList();
    }

    // ----------------------------------------------------------------- Tableau de bord

    public DashboardResponse dashboard() {
        LocalDate today = LocalDate.now();
        DateRange todayRange = new DateRange(today, today);
        DateRange monthRange = new DateRange(today.withDayOfMonth(1), today);
        // Mois précédent sur le même nombre de jours (du 1er au même quantième) pour une comparaison juste
        LocalDate previousMonthStart = monthRange.from().minusMonths(1);
        LocalDate previousMonthEnd = previousMonthStart.plusDays(monthRange.days() - 1);
        if (!previousMonthEnd.isBefore(monthRange.from())) {
            previousMonthEnd = monthRange.from().minusDays(1);
        }
        BigDecimal monthRevenue = revenue(monthRange);
        long monthDelivered = orderRepository.countInPeriod(SOLD, monthRange.start(), monthRange.end());
        BigDecimal previousMonthRevenue = revenue(new DateRange(previousMonthStart, previousMonthEnd));

        DateRange last30 = DateRange.of(null, today, 30);
        DateRange last12Months = new DateRange(YearMonth.from(today).minusMonths(11).atDay(1), today);

        List<OrderResponse> pendingList = orderRepository
                .findByStatusOrderByOrderDateAsc(OrderStatus.EN_ATTENTE, PageRequest.of(0, 5)).stream()
                .map(OrderResponse::from).toList();
        List<ReservationResponse> todayReservations = reservationRepository
                .findByReservationDateAndStatusInOrderByReservationTimeAsc(today, ReservationService.ACTIVE_STATUSES).stream()
                .map(ReservationResponse::from).toList();
        List<IngredientResponse> lowStock = ingredientRepository.findLowStock().stream()
                .map(IngredientResponse::from).toList();

        return new DashboardResponse(
                LocalDateTime.now(),
                revenue(todayRange),
                orderRepository.countInPeriod(null, todayRange.start(), todayRange.end()),
                monthRevenue,
                monthDelivered,
                growth(monthRevenue, previousMonthRevenue),
                average(monthRevenue, monthDelivered),
                orderRepository.countByStatus(OrderStatus.EN_ATTENTE),
                orderRepository.countByStatusNotIn(FINAL_STATUSES),
                todayReservations.size(),
                customerRepository.count(),
                ingredientRepository.countLowStock(),
                money(ingredientRepository.totalStockValue()),
                dailySales(last30),
                monthlySales(last12Months),
                topDishes(last30, 5),
                lowStock,
                pendingList,
                todayReservations,
                orderRepository.findTop8ByOrderByOrderDateDesc().stream().map(OrderResponse::from).toList());
    }

    // ----------------------------------------------------------------- Outils

    private BigDecimal revenue(DateRange range) {
        return money(orderRepository.sumRevenue(SOLD, range.start(), range.end()));
    }

    private static SalesPointResponse point(String period, String label, PeriodSalesRow row) {
        return row == null
                ? new SalesPointResponse(period, label, 0, money(null))
                : new SalesPointResponse(period, label, row.orderCount(), money(row.revenue()));
    }

    private static BigDecimal money(BigDecimal value) {
        return (value == null ? BigDecimal.ZERO : value).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal average(BigDecimal total, long count) {
        return count == 0 ? money(null) : money(total).divide(BigDecimal.valueOf(count), 2, RoundingMode.HALF_UP);
    }

    /** Évolution en % (une décimale) ; null si la valeur de référence est nulle. */
    private static Double growth(BigDecimal current, BigDecimal previous) {
        if (previous == null || previous.signum() == 0) {
            return null;
        }
        return round1(current.subtract(previous).multiply(BigDecimal.valueOf(100))
                .divide(previous, 4, RoundingMode.HALF_UP).doubleValue());
    }

    private static double percent(BigDecimal part, BigDecimal total) {
        if (part == null || total == null || total.signum() == 0) {
            return 0;
        }
        return round1(part.multiply(BigDecimal.valueOf(100)).divide(total, 4, RoundingMode.HALF_UP).doubleValue());
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }

    private static int checkLimit(int limit) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new InvalidRequestException("Le paramètre limit doit être compris entre 1 et " + MAX_LIMIT + ".");
        }
        return limit;
    }
}
