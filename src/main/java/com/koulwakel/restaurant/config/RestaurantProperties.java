package com.koulwakel.restaurant.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Informations publiques du restaurant (préfixe {@code app.restaurant} dans application.properties) :
 * coordonnées, horaires et zone de livraison affichés sur le site.
 * Accessible dans tous les templates, y compris les pages d'erreur, via {@code ${@restaurantProperties}}.
 */
@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.restaurant")
public class RestaurantProperties {

    private String name = "KOUL & WAKEL";
    private String tagline = "Restaurant";
    private String address = "";
    private String city = "";
    private String phone = "";
    private String email = "";
    private String deliveryZone = "";
    private String deliveryTime = "";
    private List<OpeningHours> openingHours = new ArrayList<>();

    /** Numéro composable dans un lien {@code tel:} (sans espaces). */
    public String getPhoneLink() {
        return phone == null ? "" : phone.replaceAll("[^+0-9]", "");
    }

    public String getFullAddress() {
        return city == null || city.isBlank() ? address : address + ", " + city;
    }

    @Getter
    @Setter
    public static class OpeningHours {
        private String days;
        private String hours;
    }
}
