package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.OrderItem;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.repository.projection.CategorySalesRow;
import com.koulwakel.restaurant.repository.projection.DishSalesRow;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    long countByDishId(Long dishId);

    /**
     * Plats les plus vendus : jointures OrderItem - Order - Dish - Category, SUM des quantités et du CA,
     * GROUP BY plat, tri décroissant. La taille de la page fixe le nombre de plats retournés.
     */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.DishSalesRow(
                d.id, d.name, d.imageUrl, c.name, sum(oi.quantity), sum(oi.unitPrice * oi.quantity))
            from OrderItem oi join oi.order o join oi.dish d join d.category c
            where o.status = :status and o.orderDate >= :start and o.orderDate < :end
            group by d.id, d.name, d.imageUrl, c.name
            order by sum(oi.quantity) desc, sum(oi.unitPrice * oi.quantity) desc
            """)
    List<DishSalesRow> findTopDishes(@Param("status") OrderStatus status,
                                     @Param("start") LocalDateTime start,
                                     @Param("end") LocalDateTime end,
                                     Pageable pageable);

    /** Catégories les plus populaires (CA des plats vendus par catégorie). */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.CategorySalesRow(
                c.id, c.name, sum(oi.quantity), sum(oi.unitPrice * oi.quantity))
            from OrderItem oi join oi.order o join oi.dish d join d.category c
            where o.status = :status and o.orderDate >= :start and o.orderDate < :end
            group by c.id, c.name
            order by sum(oi.unitPrice * oi.quantity) desc
            """)
    List<CategorySalesRow> salesByCategory(@Param("status") OrderStatus status,
                                           @Param("start") LocalDateTime start,
                                           @Param("end") LocalDateTime end);
}
