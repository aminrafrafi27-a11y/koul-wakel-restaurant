package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.DishIngredient;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DishIngredientRepository extends JpaRepository<DishIngredient, Long> {

    long countByIngredientId(Long ingredientId);

    /** Recette d'un plat avec ses ingrédients (JOIN FETCH : une seule requête). */
    @Query("""
            select di from DishIngredient di join fetch di.ingredient i
            where di.dish.id = :dishId order by i.name
            """)
    List<DishIngredient> findRecipe(@Param("dishId") Long dishId);
}
