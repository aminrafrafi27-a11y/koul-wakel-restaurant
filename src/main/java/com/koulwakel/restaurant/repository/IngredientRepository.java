package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Ingredient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;

@Repository
public interface IngredientRepository extends JpaRepository<Ingredient, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Ingredient> findAllByOrderByNameAsc();

    Page<Ingredient> findByNameContainingIgnoreCase(String name, Pageable pageable);

    /** JPQL : compare deux colonnes de la même ligne (stock <= seuil minimal). */
    @Query("select i from Ingredient i where i.quantityInStock <= i.minimumThreshold order by i.name")
    List<Ingredient> findLowStock();

    @Query("select count(i) from Ingredient i where i.quantityInStock <= i.minimumThreshold")
    long countLowStock();

    /** Valeur totale du stock : SUM(quantité x prix unitaire). */
    @Query("select sum(i.quantityInStock * i.unitPrice) from Ingredient i")
    BigDecimal totalStockValue();
}
