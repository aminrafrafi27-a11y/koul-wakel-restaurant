package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.stock.IngredientRequest;
import com.koulwakel.restaurant.dto.stock.IngredientResponse;
import com.koulwakel.restaurant.entity.Ingredient;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DishIngredientRepository;
import com.koulwakel.restaurant.repository.IngredientRepository;
import com.koulwakel.restaurant.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

@Service
@RequiredArgsConstructor
@Transactional
public class IngredientService {

    private final IngredientRepository ingredientRepository;
    private final DishIngredientRepository dishIngredientRepository;
    private final StockMovementRepository movementRepository;
    private final StockService stockService;

    @Transactional(readOnly = true)
    public PageResponse<IngredientResponse> search(String query, Pageable pageable) {
        String q = blankToNull(query);
        return PageResponse.of(ingredientRepository.findByNameContainingIgnoreCase(q == null ? "" : q, pageable)
                .map(IngredientResponse::from));
    }

    /** Ingrédients ayant atteint leur seuil minimal (alerte de réapprovisionnement). */
    @Transactional(readOnly = true)
    public List<IngredientResponse> findLowStock() {
        return ingredientRepository.findLowStock().stream().map(IngredientResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public IngredientResponse findById(Long id) {
        return IngredientResponse.from(getEntity(id));
    }

    public IngredientResponse create(IngredientRequest request) {
        String name = request.name().trim();
        if (ingredientRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("L'ingrédient « " + name + " » existe déjà.");
        }
        Ingredient ingredient = new Ingredient();
        ingredient.setQuantityInStock(BigDecimal.ZERO);
        apply(ingredient, request);
        ingredientRepository.save(ingredient);

        BigDecimal initial = request.initialQuantity();
        if (initial != null && initial.signum() > 0) {
            stockService.addStock(ingredient, initial, "Stock initial", null);
        }
        return IngredientResponse.from(ingredient);
    }

    /** Modifie les informations de l'ingrédient. La quantité en stock ne change que par des mouvements. */
    public IngredientResponse update(Long id, IngredientRequest request) {
        Ingredient ingredient = getEntity(id);
        String name = request.name().trim();
        if (ingredientRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException("L'ingrédient « " + name + " » existe déjà.");
        }
        apply(ingredient, request);
        return IngredientResponse.from(ingredient);
    }

    /** Refusé si l'ingrédient entre dans une recette ; sinon supprimé avec son historique de mouvements. */
    public void delete(Long id) {
        Ingredient ingredient = getEntity(id);
        long recipes = dishIngredientRepository.countByIngredientId(id);
        if (recipes > 0) {
            throw new BusinessException("L'ingrédient « " + ingredient.getName() + " » est utilisé dans " + recipes
                    + (recipes > 1 ? " recettes" : " recette") + " : retirez-le des plats concernés avant de le supprimer.");
        }
        movementRepository.deleteByIngredient(id);
        ingredientRepository.delete(ingredient);
    }

    Ingredient getEntity(Long id) {
        return ingredientRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ingrédient", id));
    }

    private void apply(Ingredient ingredient, IngredientRequest request) {
        ingredient.setName(request.name().trim());
        ingredient.setUnit(request.unit());
        ingredient.setMinimumThreshold(request.minimumThreshold());
        ingredient.setUnitPrice(request.unitPrice());
        ingredient.setSupplier(blankToNull(request.supplier()));
    }
}
