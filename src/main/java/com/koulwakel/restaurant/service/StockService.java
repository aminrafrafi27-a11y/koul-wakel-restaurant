package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.stock.StockMovementRequest;
import com.koulwakel.restaurant.dto.stock.StockMovementResponse;
import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.MovementType;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.IngredientRepository;
import com.koulwakel.restaurant.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Mouvements de stock. Toute variation de quantité passe par ce service et laisse une trace
 * (StockMovement) : le stock d'un ingrédient est toujours égal à la somme de ses mouvements.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class StockService {

    private final IngredientRepository ingredientRepository;
    private final StockMovementRepository movementRepository;

    @Transactional(readOnly = true)
    public PageResponse<StockMovementResponse> searchMovements(Long ingredientId, MovementType type,
                                                               LocalDate from, LocalDate to, Pageable pageable) {
        LocalDateTime fromDateTime = from != null ? from.atStartOfDay() : null;
        LocalDateTime toDateTime = to != null ? to.plusDays(1).atStartOfDay() : null;
        return PageResponse.of(movementRepository.search(ingredientId, type, fromDateTime, toDateTime, pageable)
                .map(StockMovementResponse::from));
    }

    @Transactional(readOnly = true)
    public StockMovementResponse findMovement(Long id) {
        return StockMovementResponse.from(movementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mouvement de stock", id)));
    }

    /** Entrée (réception) ou sortie manuelle (perte, casse, consommation hors commande). */
    public StockMovementResponse recordMovement(StockMovementRequest request) {
        Ingredient ingredient = ingredientRepository.findById(request.ingredientId())
                .orElseThrow(() -> new ResourceNotFoundException("Ingrédient", request.ingredientId()));
        String reason = blankToNull(request.reason());
        if (reason == null) {
            reason = request.type() == MovementType.ENTREE ? "Réception de marchandise" : "Sortie manuelle";
        }
        StockMovement movement = request.type() == MovementType.ENTREE
                ? addStock(ingredient, request.quantity(), reason, null)
                : removeStock(ingredient, request.quantity(), reason, null);
        return StockMovementResponse.from(movement);
    }

    /**
     * Déduit les ingrédients nécessaires à une commande. Idempotent grâce à {@code Order.stockDeducted} :
     * un second appel (nouveau changement de statut) ne déduit rien. Si un seul ingrédient manque,
     * rien n'est déduit (exception => rollback de toute la transaction).
     */
    public void deductForOrder(Order order) {
        if (order.isStockDeducted()) {
            return;
        }
        Map<Ingredient, BigDecimal> needs = requiredIngredients(order);
        List<String> missing = new ArrayList<>();
        needs.forEach((ingredient, quantity) -> {
            if (ingredient.getQuantityInStock().compareTo(quantity) < 0) {
                missing.add(ingredient.getName() + " (besoin " + quantity.stripTrailingZeros().toPlainString() + " "
                        + ingredient.getUnit().getLabel() + ", en stock "
                        + ingredient.getQuantityInStock().stripTrailingZeros().toPlainString() + ")");
            }
        });
        if (!missing.isEmpty()) {
            throw new BusinessException("Stock insuffisant pour valider la commande " + order.getOrderNumber()
                    + " : " + String.join(", ", missing) + ".");
        }
        needs.forEach((ingredient, quantity) ->
                removeStock(ingredient, quantity, "Commande " + order.getOrderNumber(), order));
        order.setStockDeducted(true);
    }

    /** Réintègre les ingrédients d'une commande annulée (uniquement s'ils avaient été déduits). */
    public void restoreForOrder(Order order) {
        if (!order.isStockDeducted()) {
            return;
        }
        requiredIngredients(order).forEach((ingredient, quantity) ->
                addStock(ingredient, quantity, "Annulation commande " + order.getOrderNumber(), order));
        order.setStockDeducted(false);
    }

    /** Quantité de chaque ingrédient nécessaire à une commande : recette x quantité commandée. */
    public Map<Ingredient, BigDecimal> requiredIngredients(Order order) {
        Map<Ingredient, BigDecimal> needs = new LinkedHashMap<>();
        for (OrderItem item : order.getItems()) {
            for (DishIngredient line : item.getDish().getIngredients()) {
                needs.merge(line.getIngredient(),
                        line.getQuantityRequired().multiply(BigDecimal.valueOf(item.getQuantity())), BigDecimal::add);
            }
        }
        return needs;
    }

    StockMovement addStock(Ingredient ingredient, BigDecimal quantity, String reason, Order order) {
        ingredient.setQuantityInStock(ingredient.getQuantityInStock().add(quantity));
        return saveMovement(ingredient, MovementType.ENTREE, quantity, reason, order);
    }

    private StockMovement removeStock(Ingredient ingredient, BigDecimal quantity, String reason, Order order) {
        if (ingredient.getQuantityInStock().compareTo(quantity) < 0) {
            throw new BusinessException("Stock insuffisant pour « " + ingredient.getName() + " » : "
                    + ingredient.getQuantityInStock().stripTrailingZeros().toPlainString() + " "
                    + ingredient.getUnit().getLabel() + " en stock.");
        }
        ingredient.setQuantityInStock(ingredient.getQuantityInStock().subtract(quantity));
        return saveMovement(ingredient, MovementType.SORTIE, quantity, reason, order);
    }

    private StockMovement saveMovement(Ingredient ingredient, MovementType type, BigDecimal quantity,
                                       String reason, Order order) {
        return movementRepository.save(StockMovement.builder()
                .ingredient(ingredient).type(type).quantity(quantity).reason(reason)
                .movementDate(LocalDateTime.now()).order(order)
                .build());
    }
}
