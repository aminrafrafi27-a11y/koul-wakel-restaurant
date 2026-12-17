package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Category;
import com.koulwakel.restaurant.entity.Dish;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/** Les recherches multicritères passent par {@link JpaSpecificationExecutor} (voir DishService). */
@Repository
public interface DishRepository extends JpaRepository<Dish, Long>, JpaSpecificationExecutor<Dish> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    long countByCategoryId(Long categoryId);

    @EntityGraph(attributePaths = "category")
    List<Dish> findByFeaturedTrueAndAvailableTrueOrderByNameAsc();

    /** Plats et leur catégorie en une seule requête (panier, plats populaires). */
    @EntityGraph(attributePaths = "category")
    List<Dish> findByIdIn(Collection<Long> ids);

    long countByAvailableTrue();

    /** Autres plats disponibles de la même catégorie (suggestions de la fiche plat). */
    @EntityGraph(attributePaths = "category")
    List<Dish> findTop4ByCategoryIdAndAvailableTrueAndIdNotOrderByFeaturedDescNameAsc(Long categoryId, Long excludedId);

    /** Requête dérivée : plats d'une catégorie dans une fourchette de prix. */
    List<Dish> findByCategoryIdAndPriceBetweenOrderByPriceAsc(Long categoryId, BigDecimal minPrice, BigDecimal maxPrice);

    /** Même recherche en JPQL, limitée aux plats disponibles (carte publique). */
    @Query("""
            select d from Dish d join fetch d.category c
            where c.id = :categoryId and d.available = true and d.price between :minPrice and :maxPrice
            order by d.price
            """)
    List<Dish> findAvailableByCategoryAndPriceRange(@Param("categoryId") Long categoryId,
                                                    @Param("minPrice") BigDecimal minPrice,
                                                    @Param("maxPrice") BigDecimal maxPrice);

    /** Déplace tous les plats d'une catégorie vers une autre (avant suppression de la première). */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Dish d set d.category = :target where d.category.id = :sourceId")
    int moveDishesToCategory(@Param("sourceId") Long sourceId, @Param("target") Category target);
}
