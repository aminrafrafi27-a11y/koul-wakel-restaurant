package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import com.koulwakel.restaurant.dto.menu.DishResponse;
import com.koulwakel.restaurant.service.CategoryService;
import com.koulwakel.restaurant.service.DishService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** « Notre menu » : catégories et plats lus en base, recherche, filtre par catégorie, tri et pagination. */
@Controller
@RequestMapping("/menu")
@RequiredArgsConstructor
public class MenuController {

    private static final int PAGE_SIZE = 12;

    /** Au-delà, la carte complète repasse en pages de {@link #PAGE_SIZE} plats. */
    private static final int GROUPED_MAX = 150;

    /** Une catégorie de la carte et ses plats, dans l'ordre de la carte. */
    public record MenuSection(CategoryResponse category, List<DishResponse> dishes) {
    }

    /** Tris proposés (clé de l'URL -> libellé). */
    static final Map<String, String> SORTS = new LinkedHashMap<>();

    static {
        SORTS.put("carte", "Ordre de la carte");
        SORTS.put("prix-asc", "Prix croissant");
        SORTS.put("prix-desc", "Prix décroissant");
        SORTS.put("nom", "Nom (A → Z)");
        SORTS.put("rapide", "Préparation la plus rapide");
    }

    private final DishService dishService;
    private final CategoryService categoryService;

    @GetMapping
    public String menu(@RequestParam(required = false) String q,
                       @RequestParam(name = "categorie", required = false) Long categoryId,
                       @RequestParam(name = "disponibles", defaultValue = "false") boolean availableOnly,
                       @RequestParam(name = "tri", defaultValue = "carte") String sortKey,
                       @RequestParam(defaultValue = "0") int page,
                       Model model) {
        String query = q == null || q.isBlank() ? null : q.trim();
        String sort = SORTS.containsKey(sortKey) ? sortKey : "carte";
        List<CategoryResponse> categories = categoryService.findAll();
        // Carte complète dans son ordre : rangée par catégorie, sur une seule page.
        // Recherche, catégorie choisie ou autre tri : grille simple, paginée.
        boolean grouped = query == null && categoryId == null && "carte".equals(sort);
        Boolean available = availableOnly ? Boolean.TRUE : null;
        PageResponse<DishResponse> dishes = dishService.search(query, categoryId, available, null, null,
                grouped ? PageRequest.of(0, GROUPED_MAX, sortOf(sort)) : PageRequest.of(Math.max(page, 0), PAGE_SIZE, sortOf(sort)));
        if (grouped && dishes.totalElements() > GROUPED_MAX) {
            grouped = false;
            dishes = dishService.search(null, null, available, null, null,
                    PageRequest.of(Math.max(page, 0), PAGE_SIZE, sortOf(sort)));
        }
        if (grouped) {
            Map<Long, List<DishResponse>> byCategory = dishes.content().stream()
                    .collect(Collectors.groupingBy(DishResponse::categoryId, LinkedHashMap::new, Collectors.toList()));
            model.addAttribute("sections", categories.stream()
                    .filter(c -> byCategory.containsKey(c.id()))
                    .map(c -> new MenuSection(c, byCategory.get(c.id())))
                    .toList());
        }

        model.addAttribute("dishes", dishes);
        model.addAttribute("categories", categories);
        model.addAttribute("selectedCategory", categories.stream()
                .filter(c -> c.id().equals(categoryId)).findFirst().orElse(null));
        model.addAttribute("q", query);
        model.addAttribute("categoryId", categoryId);
        model.addAttribute("availableOnly", availableOnly);
        model.addAttribute("sort", sort);
        model.addAttribute("sorts", SORTS);
        model.addAttribute("totalDishes", categories.stream().mapToLong(CategoryResponse::dishCount).sum());
        // Liens construits ici (paramètres absents omis, valeurs encodées) : filtres et pagination conservent la recherche
        Map<Long, String> categoryLinks = new LinkedHashMap<>();
        categories.forEach(c -> categoryLinks.put(c.id(), url(c.id(), query, sort, availableOnly)));
        model.addAttribute("allCategoriesLink", url(null, query, sort, availableOnly));
        model.addAttribute("categoryLinks", categoryLinks);
        String current = url(categoryId, query, sort, availableOnly);
        model.addAttribute("pageBase", current + (current.contains("?") ? "&" : "?") + "page=");
        return "public/menu";
    }

    @GetMapping("/{id}")
    public String dish(@PathVariable Long id, Model model) {
        DishResponse dish = dishService.findById(id);
        model.addAttribute("dish", dish);
        model.addAttribute("related", dishService.findRelated(dish.categoryId(), id));
        return "public/dish";
    }

    /** URL de la carte avec les filtres donnés (les valeurs par défaut sont omises). */
    private static String url(Long categoryId, String query, String sort, boolean availableOnly) {
        return UriComponentsBuilder.fromPath("/menu")
                .queryParamIfPresent("categorie", Optional.ofNullable(categoryId))
                .queryParamIfPresent("q", Optional.ofNullable(query))
                .queryParamIfPresent("tri", Optional.ofNullable("carte".equals(sort) ? null : sort))
                .queryParamIfPresent("disponibles", Optional.ofNullable(availableOnly ? "true" : null))
                .encode().build().toUriString();
    }

    private static Sort sortOf(String key) {
        return switch (key) {
            case "prix-asc" -> Sort.by("price").ascending().and(Sort.by("name"));
            case "prix-desc" -> Sort.by("price").descending().and(Sort.by("name"));
            case "nom" -> Sort.by("name");
            case "rapide" -> Sort.by("preparationTime").and(Sort.by("name"));
            default -> Sort.by("category.displayOrder").and(Sort.by(Sort.Direction.DESC, "featured")).and(Sort.by("name"));
        };
    }
}
