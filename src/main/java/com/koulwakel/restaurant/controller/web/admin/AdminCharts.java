package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.stats.SalesPointResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Données des graphiques au format JSON, posées dans un attribut {@code data-chart} et dessinées par admin.js
 * avec Chart.js. Une seule échelle par graphique : la seconde mesure (nombre de commandes) n'apparaît que dans
 * l'info-bulle.
 */
@Component
@RequiredArgsConstructor
public class AdminCharts {

    /** Couleur d'une série unique (vert de la maison, assez clair pour se lire sur fond blanc). */
    static final String SERIES = "#2f7d4f";
    /** Couleurs fixes des trois types de commande : sur place, à emporter, livraison. */
    static final List<String> TYPE_COLORS = List.of("#2f7d4f", "#c6922e", "#3a6ea8");

    private final JsonMapper jsonMapper;

    /** Chiffre d'affaires par période (jour, mois ou année) ; le nombre de commandes s'affiche au survol. */
    public String sales(String kind, List<SalesPointResponse> points) {
        Map<String, Object> chart = base(kind, points.stream().map(SalesPointResponse::label).toList(), "money");
        chart.put("series", List.of(series("Chiffre d'affaires", points.stream().map(SalesPointResponse::revenue).toList())));
        chart.put("extra", Map.of("name", "Commandes",
                "values", points.stream().map(SalesPointResponse::orderCount).toList()));
        return write(chart);
    }

    /** Une série de valeurs simples (barres verticales « bar » ou horizontales « hbar »). */
    public String simple(String kind, List<String> labels, String name, List<? extends Number> values, String unit) {
        Map<String, Object> chart = base(kind, labels, unit);
        chart.put("series", List.of(series(name, values)));
        return write(chart);
    }

    /** Anneau de répartition, une couleur fixe par catégorie (jamais réattribuée selon le rang). */
    public String doughnut(List<String> labels, List<? extends Number> values, List<String> colors, String unit) {
        Map<String, Object> chart = base("doughnut", labels, unit);
        chart.put("series", List.of(Map.of("name", "Répartition", "values", values, "colors", colors)));
        return write(chart);
    }

    private static Map<String, Object> base(String kind, List<String> labels, String unit) {
        Map<String, Object> chart = new LinkedHashMap<>();
        chart.put("kind", kind);
        chart.put("labels", labels);
        chart.put("unit", unit);
        return chart;
    }

    private static Map<String, Object> series(String name, List<? extends Number> values) {
        return Map.of("name", name, "values", values, "color", SERIES);
    }

    private String write(Map<String, Object> chart) {
        return jsonMapper.writeValueAsString(chart);
    }
}
