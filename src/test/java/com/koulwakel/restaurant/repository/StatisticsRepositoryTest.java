package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.*;
import com.koulwakel.restaurant.repository.projection.CategorySalesRow;
import com.koulwakel.restaurant.repository.projection.CustomerOrdersRow;
import com.koulwakel.restaurant.repository.projection.DishSalesRow;
import com.koulwakel.restaurant.repository.projection.HourlySalesView;
import com.koulwakel.restaurant.repository.projection.PeriodSalesRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/**
 * Agrégations utilisées par les statistiques, sur un jeu de données connu :
 * <ul>
 *   <li>1er nov. 12:30 — Sarra, livrée : 2 couscous (32) = 64</li>
 *   <li>1er nov. 20:15 — Walid, livrée : 1 couscous + 2 citronnades (6) = 44</li>
 *   <li>2 nov. 20:45 — Sarra, livrée : 1 tiramisu (15) = 15</li>
 *   <li>2 nov. 21:00 — Walid, annulée : 3 couscous = 96 (hors chiffre d'affaires)</li>
 *   <li>3 nov. 13:00 — Sarra, en attente : 1 citronnade = 6 (hors chiffre d'affaires)</li>
 *   <li>1er déc. 12:00 — Walid, livrée : 1 tiramisu = 15 (hors période de novembre)</li>
 * </ul>
 */
@DataJpaTest
@DisplayName("Repositories des statistiques : chiffre d'affaires, ventes par jour et par heure, classements, stock")
class StatisticsRepositoryTest {

    private static final LocalDateTime NOV_START = LocalDateTime.of(2026, 11, 1, 0, 0);
    private static final LocalDateTime DEC_START = LocalDateTime.of(2026, 12, 1, 0, 0);

    @Autowired private TestEntityManager em;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private IngredientRepository ingredientRepository;
    @Autowired private UserRepository userRepository;

    private Customer sarra;
    private Customer walid;
    private Dish couscous;
    private Dish lemonade;
    private Dish tiramisu;
    private int sequence;

    @BeforeEach
    void setUp() {
        Category mains = em.persist(Category.builder().name("Plats principaux").build());
        Category drinks = em.persist(Category.builder().name("Boissons").build());
        Category desserts = em.persist(Category.builder().name("Desserts").build());
        couscous = em.persist(dish("Couscous royal", mains, "32.00"));
        lemonade = em.persist(dish("Citronnade", drinks, "6.00"));
        tiramisu = em.persist(dish("Tiramisu", desserts, "15.00"));
        sarra = em.persist(Customer.builder().firstName("Sarra").lastName("Ben Ali").phone("+216 50 111 222").build());
        walid = em.persist(Customer.builder().firstName("Walid").lastName("Saidi").phone("+216 50 333 444").build());

        order(sarra, LocalDateTime.of(2026, 11, 1, 12, 30), OrderStatus.LIVREE, couscous, 2);
        order(walid, LocalDateTime.of(2026, 11, 1, 20, 15), OrderStatus.LIVREE, couscous, 1, lemonade, 2);
        order(sarra, LocalDateTime.of(2026, 11, 2, 20, 45), OrderStatus.LIVREE, tiramisu, 1);
        order(walid, LocalDateTime.of(2026, 11, 2, 21, 0), OrderStatus.ANNULEE, couscous, 3);
        order(sarra, LocalDateTime.of(2026, 11, 3, 13, 0), OrderStatus.EN_ATTENTE, lemonade, 1);
        order(walid, LocalDateTime.of(2026, 12, 1, 12, 0), OrderStatus.LIVREE, tiramisu, 1);
        em.flush();
        em.clear();
    }

    private static Dish dish(String name, Category category, String price) {
        return Dish.builder().name(name).category(category).price(new BigDecimal(price)).preparationTime(15).build();
    }

    /** Commande à emporter avec ses lignes (plat, quantité, plat, quantité...). */
    private void order(Customer customer, LocalDateTime date, OrderStatus status, Object... lines) {
        Order order = Order.builder().orderNumber("CMD-261101-%03d".formatted(++sequence)).orderDate(date)
                .type(OrderType.A_EMPORTER).status(status).paymentMethod(PaymentMethod.SUR_PLACE)
                .customer(customer).build();
        for (int i = 0; i < lines.length; i += 2) {
            order.addItem((Dish) lines[i], (Integer) lines[i + 1]);
        }
        order.setTotalAmount(order.computeTotal());
        em.persist(order);
    }

    @Test
    @DisplayName("CA = somme des commandes livrées de la période, bornes [début, fin[")
    void revenueCountsDeliveredOrdersOnly() {
        assertThat(orderRepository.sumRevenue(OrderStatus.LIVREE, NOV_START, DEC_START)).isEqualByComparingTo("123.00");
        assertThat(orderRepository.countInPeriod(null, NOV_START, DEC_START)).isEqualTo(5);
        assertThat(orderRepository.countInPeriod(OrderStatus.ANNULEE, NOV_START, DEC_START)).isEqualTo(1);
        assertThat(orderRepository.sumRevenue(OrderStatus.LIVREE, DEC_START, DEC_START.plusDays(1))).isEqualByComparingTo("15.00");
    }

    @Test
    @DisplayName("ventes par jour : regroupement par date (extract year/month/day)")
    void salesByDay() {
        List<PeriodSalesRow> rows = orderRepository.salesByDay(OrderStatus.LIVREE, NOV_START, DEC_START);

        assertThat(rows).extracting(PeriodSalesRow::day, PeriodSalesRow::orderCount)
                .containsExactlyInAnyOrder(tuple(1, 2L), tuple(2, 1L));
        assertThat(rows.stream().map(PeriodSalesRow::revenue).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("123.00");
    }

    @Test
    @DisplayName("ventes par mois")
    void salesByMonth() {
        List<PeriodSalesRow> rows = orderRepository.salesByMonth(OrderStatus.LIVREE,
                LocalDate.of(2026, 1, 1).atStartOfDay(), LocalDate.of(2027, 1, 1).atStartOfDay());

        assertThat(rows).extracting(PeriodSalesRow::month, PeriodSalesRow::orderCount)
                .containsExactlyInAnyOrder(tuple(11, 3L), tuple(12, 1L));
    }

    @Test
    @DisplayName("SQL natif HOUR() : ventes par heure de la journée, lues par projection d'interface")
    void salesByHourNative() {
        List<HourlySalesView> rows = orderRepository.salesByHourNative(NOV_START, DEC_START);

        assertThat(rows).extracting(HourlySalesView::getHourOfDay, HourlySalesView::getOrderCount)
                .containsExactly(tuple(12, 1L), tuple(20, 2L));
        assertThat(rows.get(1).getRevenue()).isEqualByComparingTo("59.00");
    }

    @Test
    @DisplayName("plats les plus vendus : quantités des commandes livrées, triées")
    void topDishes() {
        List<DishSalesRow> rows = orderItemRepository.findTopDishes(OrderStatus.LIVREE, NOV_START, DEC_START,
                PageRequest.of(0, 5));

        assertThat(rows).extracting(DishSalesRow::name, DishSalesRow::quantitySold, DishSalesRow::categoryName)
                .containsExactly(tuple("Couscous royal", 3L, "Plats principaux"),
                        tuple("Citronnade", 2L, "Boissons"), tuple("Tiramisu", 1L, "Desserts"));
        assertThat(rows.get(0).revenue()).isEqualByComparingTo("96.00");
    }

    @Test
    @DisplayName("CA par catégorie, de la plus rentable à la moins rentable")
    void salesByCategory() {
        List<CategorySalesRow> rows = orderItemRepository.salesByCategory(OrderStatus.LIVREE, NOV_START, DEC_START);

        assertThat(rows).extracting(CategorySalesRow::name).containsExactly("Plats principaux", "Desserts", "Boissons");
        assertThat(rows.get(0).revenue()).isEqualByComparingTo("96.00");
    }

    @Test
    @DisplayName("commandes par client (annulées exclues), du plus fidèle au moins fidèle")
    void ordersPerCustomer() {
        List<CustomerOrdersRow> rows = orderRepository.ordersPerCustomer(OrderStatus.ANNULEE, NOV_START, DEC_START,
                PageRequest.of(0, 10));

        assertThat(rows).extracting(CustomerOrdersRow::firstName, CustomerOrdersRow::orderCount)
                .containsExactly(tuple("Sarra", 3L), tuple("Walid", 1L));
        assertThat(rows.get(0).totalSpent()).isEqualByComparingTo("85.00");
    }

    @Test
    @DisplayName("dernier numéro de commande d'un préfixe (séquence journalière)")
    void lastOrderNumber() {
        assertThat(orderRepository.findLastOrderNumber("CMD-261101-")).contains("CMD-261101-006");
        assertThat(orderRepository.findLastOrderNumber("CMD-991231-")).isEmpty();
    }

    @Test
    @DisplayName("stock : ingrédients au seuil ou en dessous, valeur totale du stock")
    void lowStockAndValue() {
        em.persist(ingredient("Basilic frais", "0.400", "0.500", "30.000"));
        em.persist(ingredient("Tomates", "8.000", "8.000", "2.500"));
        em.persist(ingredient("Farine", "25.000", "5.000", "1.200"));
        em.flush();

        assertThat(ingredientRepository.findLowStock()).extracting(Ingredient::getName)
                .containsExactly("Basilic frais", "Tomates");
        assertThat(ingredientRepository.countLowStock()).isEqualTo(2);
        assertThat(ingredientRepository.totalStockValue()).isEqualByComparingTo("62.000"); // 12 + 20 + 30
    }

    @Test
    @DisplayName("connexion par identifiant ou par email, sans tenir compte de la casse")
    void loginByUsernameOrEmail() {
        em.persist(User.builder().username("mehdi").email("mehdi@koulwakel.tn").password("x").fullName("Mehdi").build());
        em.flush();

        assertThat(userRepository.findByLogin("MEHDI")).isPresent();
        assertThat(userRepository.findByLogin("Mehdi@KoulWakel.tn")).isPresent();
        assertThat(userRepository.findByLogin("inconnu")).isEmpty();
    }

    private static Ingredient ingredient(String name, String stock, String threshold, String unitPrice) {
        return Ingredient.builder().name(name).unit(MeasurementUnit.KG).quantityInStock(new BigDecimal(stock))
                .minimumThreshold(new BigDecimal(threshold)).unitPrice(new BigDecimal(unitPrice)).build();
    }
}
