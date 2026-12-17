package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.stock.StockMovementRequest;
import com.koulwakel.restaurant.dto.stock.StockMovementResponse;
import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.MovementType;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.IngredientRepository;
import com.koulwakel.restaurant.repository.StockMovementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static com.koulwakel.restaurant.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("StockService : déduction des recettes et mouvements manuels")
class StockServiceTest {

    @Mock private IngredientRepository ingredientRepository;
    @Mock private StockMovementRepository movementRepository;
    @InjectMocks private StockService service;

    private Ingredient tomatoes;
    private Ingredient mozzarella;
    private Order order;

    /** Commande : 2 pizzas (tomates 0,150 + mozzarella 0,120 par portion) et 1 bruschetta (tomates 0,100). */
    @BeforeEach
    void setUp() {
        tomatoes = ingredient(1, "Tomates", "5.000");
        mozzarella = ingredient(2, "Mozzarella", "2.000");
        Dish pizza = dish(10, "Pizza Margherita", "12.50");
        recipe(pizza, tomatoes, "0.150");
        recipe(pizza, mozzarella, "0.120");
        Dish bruschetta = dish(11, "Bruschetta", "9.00");
        recipe(bruschetta, tomatoes, "0.100");
        order = order(1, OrderType.A_EMPORTER, OrderStatus.EN_ATTENTE, customer(1));
        order.addItem(pizza, 2);
        order.addItem(bruschetta, 1);
    }

    @Test
    @DisplayName("besoins = recette x quantité, cumulés par ingrédient")
    void requiredIngredientsAreSummed() {
        var needs = service.requiredIngredients(order);

        assertThat(needs.get(tomatoes)).isEqualByComparingTo("0.400");
        assertThat(needs.get(mozzarella)).isEqualByComparingTo("0.240");
    }

    @Test
    @DisplayName("la déduction retire les quantités et trace une sortie par ingrédient, liée à la commande")
    void deductionRemovesStockAndRecordsMovements() {
        ArgumentCaptor<StockMovement> movements = ArgumentCaptor.forClass(StockMovement.class);
        when(movementRepository.save(movements.capture())).then(returnsFirstArg());

        service.deductForOrder(order);

        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("4.600");
        assertThat(mozzarella.getQuantityInStock()).isEqualByComparingTo("1.760");
        assertThat(order.isStockDeducted()).isTrue();
        List<StockMovement> saved = movements.getAllValues();
        assertThat(saved).hasSize(2).allSatisfy(m -> {
            assertThat(m.getType()).isEqualTo(MovementType.SORTIE);
            assertThat(m.getOrder()).isSameAs(order);
            assertThat(m.getReason()).isEqualTo("Commande " + order.getOrderNumber());
        });
    }

    @Test
    @DisplayName("une seconde déduction pour la même commande ne retire rien")
    void deductionIsIdempotent() {
        order.setStockDeducted(true);

        service.deductForOrder(order);

        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("5.000");
        verifyNoInteractions(movementRepository);
    }

    @Test
    @DisplayName("si un ingrédient manque, rien n'est déduit et le message le nomme")
    void insufficientStockDeductsNothing() {
        mozzarella.setQuantityInStock(new BigDecimal("0.200"));

        assertThatThrownBy(() -> service.deductForOrder(order))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Stock insuffisant pour valider la commande")
                .hasMessageContaining("Mozzarella (besoin 0.24 kg, en stock 0.2)")
                .hasMessageNotContaining("Tomates");
        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("5.000");
        assertThat(order.isStockDeducted()).isFalse();
        verify(movementRepository, never()).save(any());
    }

    @Test
    @DisplayName("l'annulation réintègre ce qui avait été déduit")
    void restorationAddsBackDeductedStock() {
        when(movementRepository.save(any(StockMovement.class))).then(returnsFirstArg());
        service.deductForOrder(order);

        service.restoreForOrder(order);

        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("5.000");
        assertThat(mozzarella.getQuantityInStock()).isEqualByComparingTo("2.000");
        assertThat(order.isStockDeducted()).isFalse();
        verify(movementRepository, times(4)).save(any(StockMovement.class));
    }

    @Test
    @DisplayName("rien n'est réintégré pour une commande jamais déduite")
    void nothingToRestoreWhenNeverDeducted() {
        service.restoreForOrder(order);

        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("5.000");
        verifyNoInteractions(movementRepository);
    }

    @Test
    @DisplayName("entrée manuelle : quantité ajoutée, motif par défaut")
    void manualEntryAddsStock() {
        when(ingredientRepository.findById(1L)).thenReturn(Optional.of(tomatoes));
        when(movementRepository.save(any(StockMovement.class))).then(returnsFirstArg());

        StockMovementResponse response = service.recordMovement(
                new StockMovementRequest(1L, MovementType.ENTREE, new BigDecimal("2.500"), "  "));

        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("7.500");
        assertThat(response.type()).isEqualTo(MovementType.ENTREE);
        assertThat(response.reason()).isEqualTo("Réception de marchandise");
        assertThat(response.orderId()).isNull();
    }

    @Test
    @DisplayName("sortie manuelle supérieure au stock : refusée")
    void manualExitBeyondStockIsRefused() {
        when(ingredientRepository.findById(1L)).thenReturn(Optional.of(tomatoes));

        assertThatThrownBy(() -> service.recordMovement(
                new StockMovementRequest(1L, MovementType.SORTIE, new BigDecimal("6"), "Casse")))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Stock insuffisant pour « Tomates »");
        assertThat(tomatoes.getQuantityInStock()).isEqualByComparingTo("5.000");
        verify(movementRepository, never()).save(any());
    }

    @Test
    @DisplayName("ingrédient inconnu : 404")
    void unknownIngredient() {
        when(ingredientRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.recordMovement(
                new StockMovementRequest(99L, MovementType.ENTREE, BigDecimal.ONE, null)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
