package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.order.DeliveryInfoRequest;
import com.koulwakel.restaurant.dto.order.OrderItemRequest;
import com.koulwakel.restaurant.dto.order.OrderRequest;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.*;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DishRepository;
import com.koulwakel.restaurant.repository.OrderRepository;
import com.koulwakel.restaurant.repository.StockMovementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;

import static com.koulwakel.restaurant.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("OrderService : création des commandes et cycle de vie des statuts")
class OrderServiceTest {

    private static final String TODAY_PREFIX = "CMD-" + LocalDate.now().format(DateTimeFormatter.ofPattern("yyMMdd")) + "-";

    @Mock private OrderRepository orderRepository;
    @Mock private DishRepository dishRepository;
    @Mock private StockMovementRepository movementRepository;
    @Mock private CustomerService customerService;
    @Mock private DiningTableService tableService;
    @Mock private DeliveryPersonService deliveryPersonService;
    @Mock private StockService stockService;

    private OrderService service;
    private Customer customer;
    private Dish pizza;
    private Dish lemonade;

    @BeforeEach
    void setUp() {
        service = new OrderService(orderRepository, dishRepository, movementRepository, customerService,
                tableService, deliveryPersonService, stockService, new BigDecimal("5.00"));
        customer = customer(1);
        pizza = dish(10, "Pizza Margherita", "12.50");
        lemonade = dish(11, "Citronnade", "8.00");
    }

    private static DeliveryInfoRequest address() {
        return new DeliveryInfoRequest(null, "45 avenue Habib Bourguiba, La Marsa", "+216 98 234 511", "2e étage");
    }

    private void stubNewOrder(Dish... dishes) {
        when(customerService.getEntity(1L)).thenReturn(customer);
        when(orderRepository.findLastOrderNumber(TODAY_PREFIX)).thenReturn(Optional.empty());
        for (Dish d : dishes) {
            when(dishRepository.findById(d.getId())).thenReturn(Optional.of(d));
        }
    }

    @Nested
    @DisplayName("Création")
    class Creation {

        @Test
        @DisplayName("livraison : total = lignes + frais, lignes du même plat regroupées, paiement à la livraison")
        void deliveryOrderTotalsAndDefaults() {
            stubNewOrder(pizza, lemonade);
            when(orderRepository.save(any(Order.class))).then(returnsFirstArg());

            OrderResponse response = service.create(new OrderRequest(OrderType.LIVRAISON, 1L, null,
                    List.of(new OrderItemRequest(10L, 1), new OrderItemRequest(11L, 1), new OrderItemRequest(10L, 1)),
                    null, address(), null, null));

            assertThat(response.totalAmount()).isEqualByComparingTo("38.00"); // 2 x 12,50 + 8,00 + 5,00
            assertThat(response.items()).hasSize(2);
            assertThat(response.items().get(0).quantity()).isEqualTo(2);
            assertThat(response.status()).isEqualTo(OrderStatus.EN_ATTENTE);
            assertThat(response.paymentMethod()).isEqualTo(PaymentMethod.A_LA_LIVRAISON);
            assertThat(response.orderNumber()).isEqualTo(TODAY_PREFIX + "001");
            assertThat(response.delivery().deliveryFee()).isEqualByComparingTo("5.00");
            assertThat(response.delivery().status()).isEqualTo(DeliveryStatus.EN_ATTENTE);
            assertThat(response.delivery().contactName()).isEqualTo("Yasmine Trabelsi");
            assertThat(customer.getAddress()).as("adresse enregistrée sur la fiche client")
                    .isEqualTo("45 avenue Habib Bourguiba, La Marsa");
        }

        @Test
        @DisplayName("le prix de chaque ligne est figé au moment de la commande")
        void unitPriceIsFrozen() {
            stubNewOrder(pizza);
            ArgumentCaptor<Order> saved = ArgumentCaptor.forClass(Order.class);
            when(orderRepository.save(saved.capture())).then(returnsFirstArg());

            service.create(new OrderRequest(OrderType.A_EMPORTER, 1L, null, List.of(new OrderItemRequest(10L, 2)),
                    null, null, null, null));
            pizza.setPrice(new BigDecimal("15.00"));

            Order order = saved.getValue();
            assertThat(order.getItems().get(0).getUnitPrice()).isEqualByComparingTo("12.50");
            assertThat(order.getTotalAmount()).isEqualByComparingTo("25.00");
            assertThat(order.computeTotal()).isEqualByComparingTo("25.00");
        }

        @Test
        @DisplayName("le numéro suit la séquence du jour")
        void orderNumberFollowsDailySequence() {
            when(customerService.getEntity(1L)).thenReturn(customer);
            when(orderRepository.findLastOrderNumber(TODAY_PREFIX)).thenReturn(Optional.of(TODAY_PREFIX + "007"));
            when(dishRepository.findById(10L)).thenReturn(Optional.of(pizza));
            when(orderRepository.save(any(Order.class))).then(returnsFirstArg());

            OrderResponse response = service.create(new OrderRequest(OrderType.A_EMPORTER, 1L, null,
                    List.of(new OrderItemRequest(10L, 1)), null, null, null, null));

            assertThat(response.orderNumber()).isEqualTo(TODAY_PREFIX + "008");
        }

        @Test
        @DisplayName("un plat indisponible est refusé et rien n'est enregistré")
        void unavailableDishIsRefused() {
            pizza.setAvailable(false);
            stubNewOrder(pizza);

            assertThatThrownBy(() -> service.create(new OrderRequest(OrderType.A_EMPORTER, 1L, null,
                    List.of(new OrderItemRequest(10L, 1)), null, null, null, null)))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("Pizza Margherita").hasMessageContaining("n'est pas disponible");
            verify(orderRepository, never()).save(any());
        }

        @Test
        @DisplayName("le mode de paiement doit correspondre au type de commande")
        void paymentMethodMustMatchType() {
            when(customerService.getEntity(1L)).thenReturn(customer);
            when(orderRepository.findLastOrderNumber(TODAY_PREFIX)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.create(new OrderRequest(OrderType.A_EMPORTER, 1L, null,
                    List.of(new OrderItemRequest(10L, 1)), null, null, PaymentMethod.A_LA_LIVRAISON, null)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Mode de paiement incompatible");
        }

        @Test
        @DisplayName("un client existant ou ses coordonnées sont obligatoires")
        void customerIsRequired() {
            assertThatThrownBy(() -> service.create(new OrderRequest(OrderType.A_EMPORTER, null, null,
                    List.of(new OrderItemRequest(10L, 1)), null, null, null, null)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Indiquez un client");
        }

        @Test
        @DisplayName("sur place : une table est obligatoire")
        void dineInNeedsATable() {
            stubNewOrder(pizza);

            assertThatThrownBy(() -> service.create(new OrderRequest(OrderType.SUR_PLACE, 1L, null,
                    List.of(new OrderItemRequest(10L, 1)), null, null, null, null)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Choisissez une table");
        }

        @Test
        @DisplayName("sur place : une table hors service est refusée")
        void outOfServiceTableIsRefused() {
            stubNewOrder(pizza);
            when(tableService.getEntity(5L)).thenReturn(table(5, 5, 4, TableStatus.HORS_SERVICE));

            assertThatThrownBy(() -> service.create(new OrderRequest(OrderType.SUR_PLACE, 1L, null,
                    List.of(new OrderItemRequest(10L, 1)), 5L, null, null, null)))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("hors service");
        }

        @Test
        @DisplayName("sur place : la table devient occupée, sans frais de livraison")
        void dineInOccupiesTheTable() {
            stubNewOrder(pizza);
            DiningTable table = table(5, 5, 4, TableStatus.DISPONIBLE);
            when(tableService.getEntity(5L)).thenReturn(table);
            when(orderRepository.save(any(Order.class))).then(returnsFirstArg());

            OrderResponse response = service.create(new OrderRequest(OrderType.SUR_PLACE, 1L, null,
                    List.of(new OrderItemRequest(10L, 2)), 5L, null, null, null));

            assertThat(table.getStatus()).isEqualTo(TableStatus.OCCUPEE);
            assertThat(response.tableNumber()).isEqualTo(5);
            assertThat(response.paymentMethod()).isEqualTo(PaymentMethod.SUR_PLACE);
            assertThat(response.totalAmount()).isEqualByComparingTo("25.00");
            assertThat(response.delivery()).isNull();
        }
    }

    @Nested
    @DisplayName("Changements de statut")
    class StatusChanges {

        private Order existing(OrderType type, OrderStatus status) {
            Order order = order(1, type, status, customer);
            order.addItem(pizza, 1);
            when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
            return order;
        }

        @Test
        @DisplayName("la confirmation déduit le stock de la recette")
        void confirmationDeductsStock() {
            Order order = existing(OrderType.A_EMPORTER, OrderStatus.EN_ATTENTE);

            OrderResponse response = service.changeStatus(1L, OrderStatus.CONFIRMEE);

            verify(stockService).deductForOrder(order);
            assertThat(response.status()).isEqualTo(OrderStatus.CONFIRMEE);
        }

        @Test
        @DisplayName("une transition hors cycle de vie est refusée sans effet")
        void invalidTransitionIsRefused() {
            Order order = existing(OrderType.A_EMPORTER, OrderStatus.EN_ATTENTE);

            assertThatThrownBy(() -> service.changeStatus(1L, OrderStatus.LIVREE))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Passage impossible");
            assertThat(order.getStatus()).isEqualTo(OrderStatus.EN_ATTENTE);
            verifyNoInteractions(stockService);
        }

        @Test
        @DisplayName("une commande à emporter ne passe jamais « En livraison »")
        void takeawayNeverGoesOutForDelivery() {
            existing(OrderType.A_EMPORTER, OrderStatus.PRETE);

            assertThatThrownBy(() -> service.changeStatus(1L, OrderStatus.EN_LIVRAISON))
                    .isInstanceOf(BusinessException.class);
        }

        @Test
        @DisplayName("le départ en livraison exige un livreur affecté")
        void departureNeedsACourier() {
            Order order = existing(OrderType.LIVRAISON, OrderStatus.PRETE);
            delivery(3, order, DeliveryStatus.EN_ATTENTE, null);

            assertThatThrownBy(() -> service.changeStatus(1L, OrderStatus.EN_LIVRAISON))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("Affectez un livreur");
            assertThat(order.getStatus()).isEqualTo(OrderStatus.PRETE);
        }

        @Test
        @DisplayName("départ en livraison : la livraison passe en cours")
        void departureStartsTheDelivery() {
            Order order = existing(OrderType.LIVRAISON, OrderStatus.PRETE);
            Delivery delivery = delivery(3, order, DeliveryStatus.ASSIGNEE,
                    courier(4, "Hela", false, DeliveryPersonStatus.ACTIF));

            service.changeStatus(1L, OrderStatus.EN_LIVRAISON);

            assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.EN_COURS);
            assertThat(order.getStatus()).isEqualTo(OrderStatus.EN_LIVRAISON);
        }

        @Test
        @DisplayName("livrée : commande payée, livraison terminée, livreur libéré")
        void deliveredOrderIsPaidAndCourierReleased() {
            Order order = existing(OrderType.LIVRAISON, OrderStatus.EN_LIVRAISON);
            Delivery delivery = delivery(3, order, DeliveryStatus.EN_COURS,
                    courier(4, "Hela", false, DeliveryPersonStatus.ACTIF));

            service.changeStatus(1L, OrderStatus.LIVREE);

            assertThat(order.isPaid()).isTrue();
            assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.LIVREE);
            assertThat(delivery.getDeliveredAt()).isNotNull();
            verify(deliveryPersonService).releaseIfIdle(delivery);
        }

        @Test
        @DisplayName("servie : la table est libérée si aucune autre commande ne l'occupe")
        void servedOrderFreesTheTable() {
            Order order = existing(OrderType.SUR_PLACE, OrderStatus.PRETE);
            DiningTable table = table(5, 5, 4, TableStatus.OCCUPEE);
            order.setTable(table);
            when(orderRepository.existsByTableIdAndStatusNotInAndIdNot(eq(5L), anyCollection(), eq(1L))).thenReturn(false);

            service.changeStatus(1L, OrderStatus.LIVREE);

            assertThat(table.getStatus()).isEqualTo(TableStatus.DISPONIBLE);
        }

        @Test
        @DisplayName("servie : la table reste occupée si une autre commande y est en cours")
        void tableStaysOccupiedWhenSharedByAnotherOrder() {
            Order order = existing(OrderType.SUR_PLACE, OrderStatus.PRETE);
            DiningTable table = table(5, 5, 4, TableStatus.OCCUPEE);
            order.setTable(table);
            when(orderRepository.existsByTableIdAndStatusNotInAndIdNot(eq(5L), anyCollection(), eq(1L))).thenReturn(true);

            service.changeStatus(1L, OrderStatus.LIVREE);

            assertThat(table.getStatus()).isEqualTo(TableStatus.OCCUPEE);
        }

        @Test
        @DisplayName("l'annulation réintègre le stock")
        void cancellationRestoresStock() {
            Order order = existing(OrderType.A_EMPORTER, OrderStatus.CONFIRMEE);

            service.changeStatus(1L, OrderStatus.ANNULEE);

            verify(stockService).restoreForOrder(order);
            assertThat(order.getStatus()).isEqualTo(OrderStatus.ANNULEE);
        }

        @Test
        @DisplayName("un échec de livraison annule la commande sans réintégrer le stock")
        void failedDeliveryCancelsWithoutRestoringStock() {
            Order order = order(1, OrderType.LIVRAISON, OrderStatus.EN_LIVRAISON, customer);
            Delivery delivery = delivery(3, order, DeliveryStatus.EN_COURS,
                    courier(4, "Hela", false, DeliveryPersonStatus.ACTIF));

            service.markDeliveryFailed(order, "Client absent");

            assertThat(order.getStatus()).isEqualTo(OrderStatus.ANNULEE);
            assertThat(order.getNotes()).isEqualTo("Livraison échouée : Client absent");
            assertThat(delivery.getStatus()).isEqualTo(DeliveryStatus.ECHOUEE);
            verify(deliveryPersonService).releaseIfIdle(delivery);
            verifyNoInteractions(stockService);
        }
    }

    @Nested
    @DisplayName("Suppression et espace client")
    class DeletionAndCustomerArea {

        @Test
        @DisplayName("une commande confirmée ne peut pas être supprimée")
        void confirmedOrderCannotBeDeleted() {
            Order order = order(1, OrderType.A_EMPORTER, OrderStatus.CONFIRMEE, customer);
            when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

            assertThatThrownBy(() -> service.delete(1L))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("annulez-la avant de la supprimer");
            verify(orderRepository, never()).delete(any(Order.class));
        }

        @Test
        @DisplayName("une commande en attente est supprimée, ses mouvements de stock sont conservés")
        void pendingOrderIsDeleted() {
            Order order = order(1, OrderType.A_EMPORTER, OrderStatus.EN_ATTENTE, customer);
            when(orderRepository.findById(1L)).thenReturn(Optional.of(order));

            service.delete(1L);

            verify(movementRepository).detachFromOrder(1L);
            verify(orderRepository).delete(order);
        }

        @Test
        @DisplayName("le client ne peut plus annuler une commande confirmée")
        void customerCannotCancelConfirmedOrder() {
            when(orderRepository.findByIdAndCustomerId(1L, 1L))
                    .thenReturn(Optional.of(order(1, OrderType.A_EMPORTER, OrderStatus.CONFIRMEE, customer)));

            assertThatThrownBy(() -> service.cancelForCustomer(1L, 1L))
                    .isInstanceOf(BusinessException.class).hasMessageContaining("ne peut plus être annulée en ligne");
        }

        @Test
        @DisplayName("la commande d'un autre client est introuvable")
        void otherCustomerOrderIsNotFound() {
            when(orderRepository.findByIdAndCustomerId(1L, 2L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.findForCustomer(1L, 2L)).isInstanceOf(ResourceNotFoundException.class);
        }
    }
}
