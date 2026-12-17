package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.stock.IngredientRequest;
import com.koulwakel.restaurant.dto.stock.IngredientResponse;
import com.koulwakel.restaurant.service.IngredientService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Tag(name = "5. Stock - Ingrédients")
@RestController
@RequestMapping("/api/ingredients")
@RequiredArgsConstructor
public class IngredientApiController {

    private final IngredientService ingredientService;

    @Operation(summary = "Rechercher des ingrédients par nom")
    @GetMapping
    public PageResponse<IngredientResponse> search(@RequestParam(required = false) String q,
                                                   @ParameterObject @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return ingredientService.search(q, pageable);
    }

    @Operation(summary = "Ingrédients en stock faible (quantité <= seuil minimal)")
    @GetMapping("/low-stock")
    public List<IngredientResponse> lowStock() {
        return ingredientService.findLowStock();
    }

    @Operation(summary = "Consulter un ingrédient")
    @GetMapping("/{id}")
    public IngredientResponse findById(@PathVariable Long id) {
        return ingredientService.findById(id);
    }

    @Operation(summary = "Créer un ingrédient", description = "initialQuantity génère un mouvement d'entrée « Stock initial ».")
    @PostMapping
    public ResponseEntity<IngredientResponse> create(@Valid @RequestBody IngredientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ingredientService.create(request));
    }

    @Operation(summary = "Modifier un ingrédient", description = "La quantité en stock ne change que par des mouvements.")
    @PutMapping("/{id}")
    public IngredientResponse update(@PathVariable Long id, @Valid @RequestBody IngredientRequest request) {
        return ingredientService.update(id, request);
    }

    @Operation(summary = "Supprimer un ingrédient", description = "Refusé (409) s'il entre dans une recette.")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        ingredientService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
