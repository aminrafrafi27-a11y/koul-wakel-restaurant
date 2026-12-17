package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@DisplayName("Page « Notre menu » : carte rangée par catégorie, grille paginée dès qu'on cherche ou trie")
class MenuPageWebTest extends IntegrationTest {

    private static final Pattern SECTION_TITLE = Pattern.compile("<h2 id=\"titre-categorie-\\d+\">([^<]+)</h2>");

    private String page(String url) throws Exception {
        return mvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private static List<String> sectionTitles(String html) {
        List<String> titles = new ArrayList<>();
        Matcher m = SECTION_TITLE.matcher(html);
        while (m.find()) {
            titles.add(m.group(1));
        }
        return titles;
    }

    private static int count(String html, String marker) {
        return html.split(Pattern.quote(marker), -1).length - 1;
    }

    @Test
    @DisplayName("carte complète : une partie par catégorie dans l'ordre de la carte, tous les plats, sans pagination")
    void fullMenuIsGroupedByCategory() throws Exception {
        String html = page("/menu");

        assertThat(sectionTitles(html)).containsSubsequence(
                "Entrées", "Plats", "Pizzas &amp; pâtes", "Burgers", "Desserts", "Boissons");
        assertThat(count(html, "class=\"lt-dish-card")).isGreaterThanOrEqualTo(27);
        assertThat(html).contains("Le 7/7", "Le Crispy", "Margherita", "4 plats")
                .doesNotContain("lt-pagination");
    }

    @Test
    @DisplayName("autre tri : grille simple de 12 plats par page, sans les parties")
    void sortedMenuIsPaginated() throws Exception {
        String html = page("/menu?tri=nom");

        assertThat(sectionTitles(html)).isEmpty();
        assertThat(count(html, "class=\"lt-dish-card")).isEqualTo(12);
        assertThat(html).contains("lt-pagination");
    }

    @Test
    @DisplayName("recherche et catégorie choisie : seulement les plats concernés, sans les parties")
    void searchAndCategoryShowFlatResults() throws Exception {
        String search = page("/menu?q=burger");
        assertThat(sectionTitles(search)).isEmpty();
        assertThat(search).contains("Le 7/7", "Le Crispy").doesNotContain(">Tiramisu<");
    }

    @Test
    @DisplayName("logo K&W et horaires 7j/7 sur toutes les pages publiques")
    void logoAndOpeningHours() throws Exception {
        String html = page("/");
        assertThat(html).contains("/images/logo-kw.svg", "7j/7", "11h – minuit");
        mvc.perform(get("/images/logo-kw.svg")).andExpect(status().isOk());
    }
}
