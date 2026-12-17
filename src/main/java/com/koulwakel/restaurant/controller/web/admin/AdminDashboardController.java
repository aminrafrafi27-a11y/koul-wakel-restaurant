package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.stats.DashboardResponse;
import com.koulwakel.restaurant.service.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

/** Tableau de bord : indicateurs du jour et du mois, ventes, plats les plus vendus, ce qui attend une action. */
@Controller
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final StatisticsService statisticsService;
    private final AdminCharts charts;

    @GetMapping
    public String dashboard(Model model) {
        DashboardResponse dashboard = statisticsService.dashboard();
        model.addAttribute("d", dashboard);
        model.addAttribute("dailyChart", charts.sales("line", dashboard.last30Days()));
        model.addAttribute("monthlyChart", charts.sales("bar", dashboard.last12Months()));
        return "admin/dashboard";
    }
}
