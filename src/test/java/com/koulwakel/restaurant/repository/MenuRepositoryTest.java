package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import com.koulwakel.restaurant.entity.Category;
import com.koulwakel.restaurant.entity.Dish;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@DataJpaTest
@DisplayName("Repositories de la carte : fourchettes de prix, comptage par catégorie, déplacement des plats")
class MenuRepositoryTest {

    @Autowired private TestEntityManager em;
    @Autowired private DishRepository dishRepository;
    @Autowired private CategoryRepository categoryRepository;

    private Category mains;
    private Category desserts;
    private Category drinks;

    @BeforeEach
    void setUp() {
        mains = em.persist(Category.builder().name("Plats principaux").displayOrder(2).build());
        desserts = em.persist(Category.builder().name("Desserts").displayOrder(3).build());
        drinks = em.persist(Category.builder().name("Boissons").displayOrder(4).build());
        dish("Couscous royal", mains, "32.00", true);
        dish("Riz sauté aux fruits de mer", mains, "42.00", true);
        dish("Ojja merguez", mains, "18.00", true);
        dish("Poisson grillé", mains, "38.00", false);
        dish("Tiramisu", desserts, "15.00", true);
        em.flush();
        em.clear();
    }

    private void dish(String name, Category category, String price, boolean available) {
        em.persist(Dish.builder().name(name).category(category).price(new BigDecimal(price))
                .preparationTime(20).available(available).build());
    }

    @Test
    @DisplayName("requête dérivée : plats d'une catégorie entre deux prix, du moins cher au plus cher")
    void derivedPriceRangeQuery() {
        List<Dish> dishes = dishRepository.findByCategoryIdAndPriceBetweenOrderByPriceAsc(
                mains.getId(), new BigDecimal("20"), new BigDecimal("40"));

        assertThat(dishes).extracting(Dish::getName).containsExactly("Couscous royal", "Poisson grillé");
    }

    @Test
    @DisplayName("JPQL : même fourchette, plats disponibles seulement, bornes incluses")
    void availableOnlyPriceRangeQuery() {
        List<Dish> dishes = dishRepository.findAvailableByCategoryAndPriceRange(
                mains.getId(), new BigDecimal("18.00"), new BigDecimal("42.00"));

        assertThat(dishes).extracting(Dish::getName)
                .containsExactly("Ojja merguez", "Couscous royal", "Riz sauté aux fruits de mer");
    }

    @Test
    @DisplayName("left join + COUNT : une catégorie vide apparaît avec 0 plat, dans l'ordre d'affichage")
    void categoriesWithDishCount() {
        List<CategoryResponse> categories = categoryRepository.findAllWithDishCount();

        assertThat(categories).extracting(CategoryResponse::name, CategoryResponse::dishCount)
                .containsExactly(tuple("Plats principaux", 4L), tuple("Desserts", 1L), tuple("Boissons", 0L));
    }

    @Test
    @DisplayName("mise à jour groupée : les plats changent de catégorie en une requête")
    void moveDishesToAnotherCategory() {
        int moved = dishRepository.moveDishesToCategory(desserts.getId(), em.find(Category.class, drinks.getId()));

        assertThat(moved).isEqualTo(1);
        assertThat(dishRepository.countByCategoryId(desserts.getId())).isZero();
        assertThat(dishRepository.countByCategoryId(drinks.getId())).isEqualTo(1);
    }

    @Test
    @DisplayName("unicité des noms sans tenir compte de la casse")
    void caseInsensitiveNames() {
        assertThat(dishRepository.existsByNameIgnoreCase("TIRAMISU")).isTrue();
        assertThat(categoryRepository.existsByNameIgnoreCaseAndIdNot("desserts", desserts.getId())).isFalse();
        assertThat(categoryRepository.existsByNameIgnoreCaseAndIdNot("desserts", mains.getId())).isTrue();
    }
}
