package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Les statistiques sont recalculées ici directement en SQL sur la table des commandes : les chiffres de l'API
 * doivent provenir de la base, pas d'un calcul en mémoire ou de valeurs figées.
 */
@DisplayName("API des statistiques : chiffres issus de la base, périodes, classements")
class StatisticsApiTest extends IntegrationTest {

    private static final LocalDate TO = LocalDate.now();
    private static final LocalDate FROM = TO.minusDays(29);

    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("indicateurs de la période = requêtes SQL sur la table orders")
    void summaryMatchesDatabase() throws Exception {
        BigDecimal revenue = jdbc.queryForObject("""
                select coalesce(sum(total_amount), 0) from orders
                where status = 'LIVREE' and order_date >= ? and order_date < ?""",
                BigDecimal.class, FROM.atStartOfDay(), TO.plusDays(1).atStartOfDay());
        Long total = jdbc.queryForObject("select count(*) from orders where order_date >= ? and order_date < ?",
                Long.class, FROM.atStartOfDay(), TO.plusDays(1).atStartOfDay());
        Long cancelled = jdbc.queryForObject("""
                select count(*) from orders where status = 'ANNULEE' and order_date >= ? and order_date < ?""",
                Long.class, FROM.atStartOfDay(), TO.plusDays(1).atStartOfDay());

        var summary = mvc.perform(get("/api/statistics/summary").param("from", FROM.toString()).param("to", TO.toString())
                        .with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value(FROM.toString()))
                .andExpect(jsonPath("$.to").value(TO.toString()))
                .andReturn();

        assertThat(revenue).isPositive();
        assertThat(new BigDecimal(read(summary, "$.revenue").toString())).isEqualByComparingTo(revenue);
        assertThat(((Number) read(summary, "$.totalOrders")).longValue()).isEqualTo(total);
        assertThat(((Number) read(summary, "$.cancelledOrders")).longValue()).isEqualTo(cancelled);
    }

    @Test
    @DisplayName("ventes par jour : la somme des journées redonne le chiffre d'affaires de la période")
    void dailySalesAddUp() throws Exception {
        var daily = mvc.perform(get("/api/statistics/sales/daily").param("from", FROM.toString()).param("to", TO.toString())
                .with(basic("admin"))).andExpect(status().isOk()).andReturn();
        var summary = mvc.perform(get("/api/statistics/summary").param("from", FROM.toString()).param("to", TO.toString())
                .with(basic("admin"))).andReturn();

        List<Number> revenues = read(daily, "$[*].revenue");
        BigDecimal sum = revenues.stream().map(n -> new BigDecimal(n.toString())).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sum).isEqualByComparingTo(new BigDecimal(read(summary, "$.revenue").toString()));
    }

    @Test
    @DisplayName("plats les plus vendus : rangs 1, 2, 3… et quantités décroissantes")
    void topDishesAreRanked() throws Exception {
        var top = mvc.perform(get("/api/statistics/top-dishes").param("limit", "5").with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)))
                .andExpect(jsonPath("$[0].rank").value(1))
                .andReturn();
        List<Number> quantities = read(top, "$[*].quantitySold");
        assertThat(quantities.stream().map(Number::longValue).toList()).isSortedAccordingTo((a, b) -> Long.compare(b, a));
    }

    @Test
    @DisplayName("tableau de bord, ventes par heure / par type, livreurs : réponses complètes")
    void otherIndicators() throws Exception {
        mvc.perform(get("/api/statistics/dashboard").with(basic("admin")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/statistics/sales/hourly").with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));
        mvc.perform(get("/api/statistics/sales/by-type").with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", not(empty())));
        mvc.perform(get("/api/statistics/couriers").with(basic("admin")))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("période incohérente : 400 avec un message clair")
    void invalidPeriod() throws Exception {
        mvc.perform(get("/api/statistics/summary").param("from", TO.toString()).param("to", FROM.toString())
                        .with(basic("admin")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(startsWith("La date de début")));
        mvc.perform(get("/api/statistics/summary").param("from", "hier").with(basic("admin")))
                .andExpect(status().isBadRequest());
    }
}
