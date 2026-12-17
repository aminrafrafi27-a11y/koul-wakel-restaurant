package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.menu.DishRequest;
import com.koulwakel.restaurant.dto.menu.DishResponse;
import com.koulwakel.restaurant.dto.menu.RecipeLineRequest;
import com.koulwakel.restaurant.dto.menu.RecipeLineResponse;
import com.koulwakel.restaurant.service.DishService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;

@Tag(name = "1. Carte - Plats")
@RestController
@RequestMapping("/api/dishes")
@RequiredArgsConstructor
public class DishApiController {

    private final DishService dishService;

    @Operation(summary = "Rechercher des plats",
            description = "Recherche multicritère paginée : texte (nom/description), catégorie, disponibilité, fourchette de prix.")
    @GetMapping
    public PageResponse<DishResponse> search(@RequestParam(required = false) String q,
                                             @RequestParam(required = false) Long categoryId,
                                             @RequestParam(required = false) Boolean available,
                                             @RequestParam(required = false) BigDecimal minPrice,
                                             @RequestParam(required = false) BigDecimal maxPrice,
                                             @ParameterObject @PageableDefault(size = 12, sort = "name") Pageable pageable) {
        return dishService.search(q, categoryId, available, minPrice, maxPrice, pageable);
    }

    @Operation(summary = "Plats d'une catégorie dans une fourchette de prix",
            description = "availableOnly=true : uniquement les plats disponibles (carte publique).")
    @GetMapping("/category/{categoryId}")
    public List<DishResponse> byCategoryAndPrice(@PathVariable Long categoryId,
                                                 @RequestParam(required = false) BigDecimal minPrice,
                                                 @RequestParam(required = false) BigDecimal maxPrice,
                                                 @RequestParam(defaultValue = "false") boolean availableOnly) {
        return dishService.findByCategoryAndPriceRange(categoryId, minPrice, maxPrice, availableOnly);
    }

    @Operation(summary = "Plats mis en avant (page d'accueil)")
    @GetMapping("/featured")
    public List<DishResponse> featured() {
        return dishService.findFeatured();
    }

    @Operation(summary = "Consulter un plat")
    @GetMapping("/{id}")
    public DishResponse findById(@PathVariable Long id) {
        return dishService.findById(id);
    }

    @Operation(summary = "Créer un plat")
    @PostMapping
    public ResponseEntity<DishResponse> create(@Valid @RequestBody DishRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(dishService.create(request));
    }

    @Operation(summary = "Modifier un plat")
    @PutMapping("/{id}")
    public DishResponse update(@PathVariable Long id, @Valid @RequestBody DishRequest request) {
        return dishService.update(id, request);
    }

    @Operation(summary = "Rendre un plat disponible / indisponible")
    @PatchMapping("/{id}/availability")
    public DishResponse updateAvailability(@PathVariable Long id, @RequestParam boolean available) {
        return dishService.updateAvailability(id, available);
    }

    @Operation(summary = "Téléverser la photo d'un plat (JPEG, PNG ou WebP, 5 Mo max)")
    @PostMapping(value = "/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DishResponse uploadImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        return dishService.uploadImage(id, file);
    }

    @Operation(summary = "Supprimer un plat", description = "Refusé (409) si le plat a déjà été commandé.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        dishService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Consulter la recette d'un plat (ingrédients et quantités par portion)")
    @GetMapping("/{id}/ingredients")
    public List<RecipeLineResponse> getRecipe(@PathVariable Long id) {
        return dishService.getRecipe(id);
    }

    @Operation(summary = "Remplacer la recette d'un plat")
    @PutMapping("/{id}/ingredients")
    public List<RecipeLineResponse> replaceRecipe(@PathVariable Long id,
                                                  @RequestBody List<@Valid RecipeLineRequest> lines) {
        return dishService.replaceRecipe(id, lines);
    }
}
