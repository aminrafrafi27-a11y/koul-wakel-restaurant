package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.exception.InvalidRequestException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * Période de dates incluses [from, to], convertie en intervalle semi-ouvert [start, end[ pour les requêtes
 * sur des LocalDateTime (end = lendemain de {@code to} à 00:00).
 */
public record DateRange(LocalDate from, LocalDate to) {

    /** 10 ans maximum : protège la base contre des agrégations démesurées. */
    private static final long MAX_DAYS = 3660;

    public DateRange {
        if (from.isAfter(to)) {
            throw new InvalidRequestException("La date de début (" + from + ") doit précéder la date de fin (" + to + ").");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_DAYS) {
            throw new InvalidRequestException("Période trop longue : 10 ans maximum.");
        }
    }

    /** Période demandée, ou les {@code defaultDays} derniers jours (aujourd'hui inclus) si non précisée. */
    public static DateRange of(LocalDate from, LocalDate to, int defaultDays) {
        LocalDate end = to != null ? to : LocalDate.now();
        LocalDate start = from != null ? from : end.minusDays(defaultDays - 1L);
        return new DateRange(start, end);
    }

    public LocalDateTime start() {
        return from.atStartOfDay();
    }

    public LocalDateTime end() {
        return to.plusDays(1).atStartOfDay();
    }

    public long days() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    /** Période précédente de même durée (pour calculer une évolution). */
    public DateRange previous() {
        return new DateRange(from.minusDays(days()), from.minusDays(1));
    }
}
