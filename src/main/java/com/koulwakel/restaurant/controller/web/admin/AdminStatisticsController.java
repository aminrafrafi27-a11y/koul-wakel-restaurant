package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.stats.CategorySalesResponse;
import com.koulwakel.restaurant.dto.stats.HourlySalesResponse;
import com.koulwakel.restaurant.dto.stats.SalesPointResponse;
import com.koulwakel.restaurant.dto.stats.TypeSalesResponse;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.service.DateRange;
import com.koulwakel.restaurant.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.List;

/**
 * Statistiques (administrateur) sur une période choisie : chiffre d'affaires par jour ou par mois, par année,
 * par heure, par type de commande, plats et catégories les plus vendus, meilleurs clients, livreurs,
 * consommation d'ingrédients.
 */
@Controller
@RequestMapping("/admin/statistiques")
@RequiredArgsConstructor
public class AdminStatisticsController {

    /** Au-delà de trois mois, le chiffre d'affaires est regroupé par mois. */
    private static final int DAILY_LIMIT = 92;

    private final StatisticsService statisticsService;
    private final AdminCharts charts;

    @GetMapping
    public String statistics(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                             @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                             Model model) {
        DateRange range;
        try {
            range = DateRange.of(du, au, 30);
        } catch (InvalidRequestException e) {
            model.addAttribute("error", e.getMessage() + " La période des 30 derniers jours est affichée.");
            range = DateRange.of(null, null, 30);
        }
        boolean daily = range.days() <= DAILY_LIMIT;
        List<SalesPointResponse> sales = daily ? statisticsService.dailySales(range) : statisticsService.monthlySales(range);
        List<HourlySalesResponse> hourly = statisticsService.hourlySales(range);
        List<TypeSalesResponse> byType = statisticsService.salesByType(range);
        List<CategorySalesResponse> categories = statisticsService.categorySales(range);

        model.addAttribute("range", range);
        model.addAttribute("summary", statisticsService.summary(range));
        model.addAttribute("daily", daily);
        model.addAttribute("sales", sales);
        model.addAttribute("salesChart", charts.sales(daily ? "line" : "bar", sales));
        model.addAttribute("yearlyChart", charts.sales("bar", statisticsService.yearlySales()));
        model.addAttribute("hourlyChart", charts.simple("bar", hourly.stream().map(HourlySalesResponse::label).toList(),
                "Commandes", hourly.stream().map(HourlySalesResponse::orderCount).toList(), "count"));
        model.addAttribute("byType", byType);
        model.addAttribute("typeChart", charts.doughnut(byType.stream().map(TypeSalesResponse::label).toList(),
                byType.stream().map(TypeSalesResponse::revenue).toList(),
                byType.stream().map(t -> AdminCharts.TYPE_COLORS.get(t.type().ordinal())).toList(), "money"));
        model.addAttribute("categories", categories);
        model.addAttribute("categoryChart", charts.simple("hbar", categories.stream().map(CategorySalesResponse::name).toList(),
                "Chiffre d'affaires", categories.stream().map(CategorySalesResponse::revenue).toList(), "money"));
        model.addAttribute("statuses", statisticsService.ordersByStatus(range));
        model.addAttribute("topDishes", statisticsService.topDishes(range, 10));
        model.addAttribute("topCustomers", statisticsService.topCustomers(range, 10));
        model.addAttribute("couriers", statisticsService.courierStats(range));
        model.addAttribute("consumption", statisticsService.ingredientConsumption(range, 10));
        model.addAttribute("today", LocalDate.now());
        return "admin/statistics";
    }
}
