package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.delivery.DeliveryResponse;
import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.*;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DeliveryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.koulwakel.restaurant.service.Fixtures.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeliveryService : affectation des livreurs et suivi des courses")
class DeliveryServiceTest {

    @Mock private DeliveryRepository deliveryRepository;
    @Mock private DeliveryPersonService deliveryPersonService;
    @Mock private OrderService orderService;
    @InjectMocks private DeliveryService service;

    private Order order;
    private Delivery delivery;
    private DeliveryPerson hela;

    @BeforeEach
    void setUp() {
        order = order(1, OrderType.LIVRAISON, OrderStatus.CONFIRMEE, customer(1));
        delivery = delivery(3, order, DeliveryStatus.EN_ATTENTE, null);
        hela = courier(4, "Hela", true, DeliveryPersonStatus.ACTIF);
    }

    private void stubDelivery() {
        when(deliveryRepository.findById(3L)).thenReturn(Optional.of(delivery));
    }

    @ParameterizedTest(name = "commande {0} : affectation refusée")
    @EnumSource(value = OrderStatus.class, names = {"EN_ATTENTE", "EN_LIVRAISON", "LIVREE", "ANNULEE"})
    @DisplayName("un livreur ne s'affecte qu'à une commande confirmée et pas encore partie")
    void assignmentNeedsAConfirmedOrder(OrderStatus status) {
        order.setStatus(status);
        stubDelivery();

        assertThatThrownBy(() -> service.assign(3L, 4L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("Impossible d'affecter un livreur");
        verify(deliveryPersonService, never()).getEntity(anyLong());
    }

    @Test
    @DisplayName("un livreur déjà en course est refusé")
    void busyCourierIsRefused() {
        stubDelivery();
        hela.setAvailable(false);
        when(deliveryPersonService.getEntity(4L)).thenReturn(hela);

        assertThatThrownBy(() -> service.assign(3L, 4L))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Hela Mansour n'est pas disponible (déjà en course ou indisponible)");
        assertThat(delivery.getDeliveryPerson()).isNull();
    }

    @Test
    @DisplayName("un livreur en congé est refusé")
    void courierOnLeaveIsRefused() {
        stubDelivery();
        hela.setStatus(DeliveryPersonStatus.EN_CONGE);
        when(deliveryPersonService.getEntity(4L)).thenReturn(hela);

        assertThatThrownBy(() -> service.assign(3L, 4L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("n'est pas disponible");
    }

    @Test
    @DisplayName("affectation : livraison assignée, livreur indisponible pour une autre course")
    void assignmentReservesTheCourier() {
        stubDelivery();
        when(deliveryPersonService.getEntity(4L)).thenReturn(hela);

        DeliveryResponse response = service.assign(3L, 4L);

        assertThat(response.status()).isEqualTo(DeliveryStatus.ASSIGNEE);
        assertThat(response.deliveryPersonName()).isEqualTo("Hela Mansour");
        assertThat(response.assignedAt()).isNotNull();
        assertThat(hela.isAvailable()).isFalse();
        verify(deliveryPersonService, never()).releaseIfIdle(any());
    }

    @Test
    @DisplayName("réaffectation : l'ancien livreur est libéré")
    void reassignmentReleasesThePreviousCourier() {
        DeliveryPerson sami = courier(5, "Sami", false, DeliveryPersonStatus.ACTIF);
        delivery.setDeliveryPerson(sami);
        delivery.setStatus(DeliveryStatus.ASSIGNEE);
        stubDelivery();
        when(deliveryPersonService.getEntity(4L)).thenReturn(hela);

        service.assign(3L, 4L);

        verify(deliveryPersonService).releaseIfIdle(delivery);
        assertThat(delivery.getDeliveryPerson()).isSameAs(hela);
    }

    @Test
    @DisplayName("réaffecter le même livreur ne change rien")
    void sameCourierIsANoOp() {
        delivery.setDeliveryPerson(hela);
        delivery.setStatus(DeliveryStatus.ASSIGNEE);
        stubDelivery();

        service.assign(3L, 4L);

        verify(deliveryPersonService, never()).getEntity(anyLong());
    }

    @Test
    @DisplayName("le départ exige une livraison assignée")
    void startNeedsAnAssignedDelivery() {
        stubDelivery();

        assertThatThrownBy(() -> service.start(3L))
                .isInstanceOf(BusinessException.class).hasMessageContaining("assignée à un livreur avant le départ");
        verifyNoInteractions(orderService);
    }

    @Test
    @DisplayName("départ : la commande passe « En livraison »")
    void startMovesTheOrderOut() {
        delivery.setStatus(DeliveryStatus.ASSIGNEE);
        stubDelivery();

        service.start(3L);

        verify(orderService).changeStatus(1L, OrderStatus.EN_LIVRAISON);
    }

    @Test
    @DisplayName("seule une livraison en cours peut être marquée livrée")
    void completeNeedsADeliveryInProgress() {
        delivery.setStatus(DeliveryStatus.ASSIGNEE);
        stubDelivery();

        assertThatThrownBy(() -> service.complete(3L)).isInstanceOf(BusinessException.class);
        verifyNoInteractions(orderService);
    }

    @Test
    @DisplayName("livrée : la commande passe « Livrée »")
    void completeDeliversTheOrder() {
        delivery.setStatus(DeliveryStatus.EN_COURS);
        stubDelivery();

        service.complete(3L);

        verify(orderService).changeStatus(1L, OrderStatus.LIVREE);
    }

    @Test
    @DisplayName("échec : refusé tant qu'aucun livreur n'est parti ou affecté")
    void failureNeedsAnAssignedOrRunningDelivery() {
        stubDelivery();

        assertThatThrownBy(() -> service.fail(3L, "Client absent")).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("échec : la commande est déclarée échouée avec son motif")
    void failureIsForwardedWithItsReason() {
        delivery.setStatus(DeliveryStatus.EN_COURS);
        stubDelivery();

        service.fail(3L, "Client absent");

        verify(orderService).markDeliveryFailed(order, "Client absent");
    }

    @Test
    @DisplayName("un livreur ne peut pas faire avancer la livraison d'un autre")
    void courierCannotTouchSomeoneElsesDelivery() {
        when(deliveryRepository.findByIdAndDeliveryPersonId(3L, 9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.startForCourier(3L, 9L)).isInstanceOf(ResourceNotFoundException.class);
        verifyNoInteractions(orderService);
    }
}
