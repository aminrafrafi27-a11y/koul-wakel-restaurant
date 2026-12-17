package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.koulwakel.restaurant.entity.enums.OrderStatus.*;
import static org.assertj.core.api.Assertions.*;

@DisplayName("Règles pures : cycle de vie des commandes, périodes, mots de passe")
class BusinessRulesTest {

    @Nested
    @DisplayName("Cycle de vie d'une commande")
    class OrderLifecycle {

        @Test
        @DisplayName("chaque étape n'ouvre que la suivante (et l'annulation jusqu'à « Prête »)")
        void allowedTransitions() {
            assertThat(EN_ATTENTE.allowedTransitions()).containsExactlyInAnyOrder(CONFIRMEE, ANNULEE);
            assertThat(CONFIRMEE.allowedTransitions()).containsExactlyInAnyOrder(EN_PREPARATION, ANNULEE);
            assertThat(EN_PREPARATION.allowedTransitions()).containsExactlyInAnyOrder(PRETE, ANNULEE);
            assertThat(EN_LIVRAISON.allowedTransitions()).containsExactly(LIVREE);
            assertThat(LIVREE.allowedTransitions()).isEmpty();
            assertThat(ANNULEE.allowedTransitions()).isEmpty();
        }

        @Test
        @DisplayName("une commande prête part en livraison ou est servie selon son type")
        void readyOrderDependsOnType() {
            assertThat(PRETE.nextStatusesFor(OrderType.LIVRAISON)).containsExactlyInAnyOrder(EN_LIVRAISON, ANNULEE);
            assertThat(PRETE.nextStatusesFor(OrderType.SUR_PLACE)).containsExactlyInAnyOrder(LIVREE, ANNULEE);
            assertThat(PRETE.canTransitionTo(EN_LIVRAISON, OrderType.A_EMPORTER)).isFalse();
            assertThat(EN_ATTENTE.canTransitionTo(LIVREE, OrderType.A_EMPORTER)).isFalse();
        }

        @Test
        @DisplayName("frise de suivi : l'étape « En livraison » n'existe que pour une livraison")
        void progressSteps() {
            assertThat(OrderStatus.progressFor(OrderType.LIVRAISON)).hasSize(6).contains(EN_LIVRAISON);
            assertThat(OrderStatus.progressFor(OrderType.SUR_PLACE)).hasSize(5).doesNotContain(EN_LIVRAISON);
            assertThat(OrderStatus.finalLabelFor(OrderType.SUR_PLACE)).isEqualTo("Servie");
        }
    }

    @Nested
    @DisplayName("Périodes des statistiques")
    class Periods {

        @Test
        @DisplayName("bornes incluses, converties en intervalle semi-ouvert [début, lendemain de fin[")
        void halfOpenInterval() {
            DateRange range = new DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

            assertThat(range.days()).isEqualTo(30);
            assertThat(range.start()).isEqualTo(LocalDateTime.of(2026, 11, 1, 0, 0));
            assertThat(range.end()).isEqualTo(LocalDateTime.of(2026, 12, 1, 0, 0));
        }

        @Test
        @DisplayName("période précédente de même durée (pour l'évolution)")
        void previousPeriod() {
            DateRange previous = new DateRange(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30)).previous();

            assertThat(previous.from()).isEqualTo(LocalDate.of(2026, 10, 2));
            assertThat(previous.to()).isEqualTo(LocalDate.of(2026, 10, 31));
        }

        @Test
        @DisplayName("par défaut : les N derniers jours, aujourd'hui compris")
        void defaultPeriod() {
            DateRange range = DateRange.of(null, null, 30);

            assertThat(range.to()).isEqualTo(LocalDate.now());
            assertThat(range.days()).isEqualTo(30);
        }

        @Test
        @DisplayName("période à l'envers ou de plus de 10 ans : refusée")
        void invalidPeriods() {
            assertThatThrownBy(() -> new DateRange(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)))
                    .isInstanceOf(InvalidRequestException.class).hasMessageContaining("doit précéder");
            assertThatThrownBy(() -> new DateRange(LocalDate.of(2010, 1, 1), LocalDate.of(2026, 1, 1)))
                    .isInstanceOf(InvalidRequestException.class).hasMessageContaining("10 ans maximum");
        }
    }

    @Nested
    @DisplayName("Mots de passe")
    class Passwords {

        @Test
        @DisplayName("72 octets acceptés, au-delà refusé (un caractère accentué compte double)")
        void bcryptLimit() {
            assertThatCode(() -> PasswordPolicy.check("a1".repeat(36))).doesNotThrowAnyException();
            assertThatThrownBy(() -> PasswordPolicy.check("é1".repeat(25)))
                    .isInstanceOf(InvalidRequestException.class).hasMessageContaining("72 octets maximum");
        }
    }
}
