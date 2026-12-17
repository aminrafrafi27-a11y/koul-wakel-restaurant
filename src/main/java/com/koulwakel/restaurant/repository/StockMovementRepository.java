package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.StockMovement;
import com.koulwakel.restaurant.entity.enums.MovementType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.koulwakel.restaurant.repository.projection.IngredientConsumptionRow;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    /** Historique filtrable (ingrédient, type, période : tous facultatifs). */
    @Query("""
            select m from StockMovement m join m.ingredient i
            where (:ingredientId is null or i.id = :ingredientId)
              and (:type is null or m.type = :type)
              and (:from is null or m.movementDate >= :from)
              and (:to is null or m.movementDate < :to)
            """)
    @EntityGraph(attributePaths = {"ingredient", "order", "order.delivery"})
    Page<StockMovement> search(@Param("ingredientId") Long ingredientId,
                               @Param("type") MovementType type,
                               @Param("from") LocalDateTime from,
                               @Param("to") LocalDateTime to,
                               Pageable pageable);

    /**
     * Consommation nette des ingrédients par les commandes (sorties - réintégrations après annulation),
     * valorisée au prix unitaire, du plus coûteux au moins coûteux.
     */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.IngredientConsumptionRow(
                i.id, i.name, i.unit,
                sum(case when m.type = com.koulwakel.restaurant.entity.enums.MovementType.SORTIE then m.quantity else -m.quantity end),
                sum(case when m.type = com.koulwakel.restaurant.entity.enums.MovementType.SORTIE then m.quantity else -m.quantity end) * i.unitPrice)
            from StockMovement m join m.ingredient i
            where m.order is not null and m.movementDate >= :start and m.movementDate < :end
            group by i.id, i.name, i.unit, i.unitPrice
            order by sum(case when m.type = com.koulwakel.restaurant.entity.enums.MovementType.SORTIE then m.quantity else -m.quantity end) * i.unitPrice desc
            """)
    List<IngredientConsumptionRow> consumptionByIngredient(@Param("start") LocalDateTime start,
                                                           @Param("end") LocalDateTime end,
                                                           Pageable pageable);

    /** Conserve l'historique quand une commande est supprimée : on retire seulement le lien. */
    @Modifying(flushAutomatically = true)
    @Query("update StockMovement m set m.order = null where m.order.id = :orderId")
    int detachFromOrder(@Param("orderId") Long orderId);

    @Modifying(flushAutomatically = true)
    @Query("delete from StockMovement m where m.ingredient.id = :ingredientId")
    int deleteByIngredient(@Param("ingredientId") Long ingredientId);
}
