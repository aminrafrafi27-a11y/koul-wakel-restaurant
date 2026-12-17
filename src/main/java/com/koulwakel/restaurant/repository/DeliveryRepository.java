package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Delivery;
import com.koulwakel.restaurant.entity.enums.DeliveryStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.koulwakel.restaurant.repository.projection.CourierStatsRow;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    long countByDeliveryPersonId(Long deliveryPersonId);

    /** Le livreur a-t-il d'autres livraisons actives que celle-ci ? */
    boolean existsByDeliveryPersonIdAndStatusInAndIdNot(Long deliveryPersonId, Collection<DeliveryStatus> statuses, Long id);

    boolean existsByDeliveryPersonIdAndStatusIn(Long deliveryPersonId, Collection<DeliveryStatus> statuses);

    /** Historique des livraisons d'un livreur, les plus récentes d'abord. */
    Page<Delivery> findByDeliveryPersonIdOrderByOrderOrderDateDesc(Long deliveryPersonId, Pageable pageable);

    /** Espace livreur : ses livraisons dans certains statuts (ex. en cours). */
    Page<Delivery> findByDeliveryPersonIdAndStatusInOrderByOrderOrderDateDesc(Long deliveryPersonId,
                                                                              Collection<DeliveryStatus> statuses,
                                                                              Pageable pageable);

    /** Espace livreur : une livraison n'est visible que si elle lui est affectée. */
    Optional<Delivery> findByIdAndDeliveryPersonId(Long id, Long deliveryPersonId);

    /** Activité des livreurs : COUNT et SUM(CASE WHEN ...) par livreur sur la période de commande. */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.CourierStatsRow(
                p.id, p.firstName, p.lastName, count(d),
                sum(case when d.status = com.koulwakel.restaurant.entity.enums.DeliveryStatus.LIVREE then 1 else 0 end),
                sum(case when d.status = com.koulwakel.restaurant.entity.enums.DeliveryStatus.ECHOUEE then 1 else 0 end))
            from Delivery d join d.deliveryPerson p join d.order o
            where o.orderDate >= :start and o.orderDate < :end
            group by p.id, p.firstName, p.lastName
            order by count(d) desc
            """)
    List<CourierStatsRow> courierStats(@Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** Liste filtrée (statut et/ou livreur facultatifs), jointure sur la commande pour le tri par date. */
    @Query("""
            select d from Delivery d join d.order o left join d.deliveryPerson p
            where (:status is null or d.status = :status)
              and (:personId is null or p.id = :personId)
            order by o.orderDate desc
            """)
    @EntityGraph(attributePaths = {"order", "order.customer", "deliveryPerson"})
    Page<Delivery> search(@Param("status") DeliveryStatus status,
                          @Param("personId") Long personId,
                          Pageable pageable);

    long countByStatus(DeliveryStatus status);
}
