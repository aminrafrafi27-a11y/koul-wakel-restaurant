package com.koulwakel.restaurant.config;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Mise en forme partagée par les templates Thymeleaf, appelée via {@code ${@fmt.money(montant)}}. */
@Component("fmt")
public class ViewFormatter {

    private static final DateTimeFormatter LONG_DATE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.FRENCH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRENCH);

    /** Montant en dinars tunisiens : « 1 234,50 DT ». */
    public String money(BigDecimal amount) {
        BigDecimal value = amount == null ? BigDecimal.ZERO : amount;
        return String.format(Locale.FRANCE, "%,.2f DT", value).replace(' ', ' ');
    }

    /** Durée en minutes : « 25 min » ou « 1 h 10 ». */
    public String minutes(int minutes) {
        if (minutes < 60) {
            return minutes + " min";
        }
        int rest = minutes % 60;
        return minutes / 60 + " h" + (rest == 0 ? "" : " " + String.format("%02d", rest));
    }

    /** Date longue en français, quelle que soit la langue du navigateur : « mardi 8 décembre 2026 ». */
    public String longDate(LocalDate date) {
        return date == null ? "" : date.format(LONG_DATE);
    }

    /** Date et heure en français : « 8 décembre 2026 à 20:30 ». */
    public String dateTime(LocalDateTime dateTime) {
        return dateTime == null ? "" : dateTime.format(DATE_TIME);
    }
}
