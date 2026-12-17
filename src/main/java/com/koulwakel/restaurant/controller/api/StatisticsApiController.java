package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.stats.*;
import com.koulwakel.restaurant.service.DateRange;
import com.koulwakel.restaurant.service.StatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Statistiques de ventes. Toutes les routes à période acceptent {@code from} et {@code to} (AAAA-MM-JJ, inclus) ;
 * par défaut : les 30 derniers jours (12 derniers mois pour la vue mensuelle).
 */
@Tag(name = "6. Statistiques")
@RestController
@RequestMapping("/api/statistics")
@RequiredArgsConstructor
public class StatisticsApiController {

    private static final int DEFAULT_DAYS = 30;

    private final StatisticsService statisticsService;

    @Operation(summary = "Tableau de bord administrateur",
            description = "CA du jour et du mois, commandes en attente / en cours, réservations du jour, clients, "
                    + "stock faible, ventes des 30 derniers jours et des 12 derniers mois, plats les plus vendus.")
    @GetMapping("/dashboard")
    public DashboardResponse dashboard() {
        return statisticsService.dashboard();
    }

    @Operation(summary = "Indicateurs d'une période",
            description = "CA, commandes livrées / totales / annulées, panier moyen, réservations, nouveaux clients, "
                    + "évolution par rapport à la période précédente de même durée.")
    @GetMapping("/summary")
    public PeriodSummaryResponse summary(@Parameter(description = "Début (inclus)") @RequestParam(required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @Parameter(description = "Fin (incluse)") @RequestParam(required = false)
                                         @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.summary(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Chiffre d'affaires journalier")
    @GetMapping("/sales/daily")
    public List<SalesPointResponse> daily(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.dailySales(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Chiffre d'affaires mensuel (12 derniers mois par défaut)")
    @GetMapping("/sales/monthly")
    public List<SalesPointResponse> monthly(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : YearMonth.from(end).minusMonths(11).atDay(1);
        return statisticsService.monthlySales(new DateRange(start, end));
    }

    @Operation(summary = "Chiffre d'affaires annuel (tout l'historique)")
    @GetMapping("/sales/yearly")
    public List<SalesPointResponse> yearly() {
        return statisticsService.yearlySales();
    }

    @Operation(summary = "Ventes par heure de la journée (requête SQL native)")
    @GetMapping("/sales/hourly")
    public List<HourlySalesResponse> hourly(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.hourlySales(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Ventes par type de commande")
    @GetMapping("/sales/by-type")
    public List<TypeSalesResponse> byType(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.salesByType(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Nombre de commandes par statut")
    @GetMapping("/orders-by-status")
    public List<StatusCountResponse> ordersByStatus(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.ordersByStatus(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Plats les plus vendus")
    @GetMapping("/top-dishes")
    public List<TopDishResponse> topDishes(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                           @RequestParam(defaultValue = "10") int limit) {
        return statisticsService.topDishes(DateRange.of(from, to, DEFAULT_DAYS), limit);
    }

    @Operation(summary = "Catégories les plus populaires (part du CA des plats)")
    @GetMapping("/categories")
    public List<CategorySalesResponse> categories(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                  @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.categorySales(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Nombre de commandes par client (meilleurs clients)")
    @GetMapping("/top-customers")
    public List<CustomerRankingResponse> topCustomers(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                                                      @RequestParam(defaultValue = "10") int limit) {
        return statisticsService.topCustomers(DateRange.of(from, to, DEFAULT_DAYS), limit);
    }

    @Operation(summary = "Activité des livreurs (livraisons, réussites, échecs)")
    @GetMapping("/couriers")
    public List<CourierStatsResponse> couriers(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return statisticsService.courierStats(DateRange.of(from, to, DEFAULT_DAYS));
    }

    @Operation(summary = "Ingrédients les plus consommés par les commandes (en coût)")
    @GetMapping("/ingredient-consumption")
    public List<IngredientConsumptionResponse> ingredientConsumption(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "10") int limit) {
        return statisticsService.ingredientConsumption(DateRange.of(from, to, DEFAULT_DAYS), limit);
    }
}
