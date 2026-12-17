package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Order;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.repository.projection.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Commandes. Les périodes sont des intervalles semi-ouverts [start, end[ : end = lendemain 00:00.
 * Recherche multicritère via {@link JpaSpecificationExecutor} (voir OrderService).
 * Les listes chargent la livraison dans la même requête : côté Order, la relation OneToOne (mappedBy)
 * ne peut pas être paresseuse et provoquerait sinon une requête par commande.
 */
@Repository
public interface OrderRepository extends JpaRepository<Order, Long>, JpaSpecificationExecutor<Order> {

    // ----------------------------------------------------------------- Requêtes dérivées

    @Override
    @EntityGraph(attributePaths = "delivery")
    Page<Order> findAll(Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "delivery")
    Page<Order> findAll(Specification<Order> spec, Pageable pageable);

    Optional<Order> findByOrderNumberIgnoreCase(String orderNumber);

    long countByTableId(Long tableId);

    long countByCustomerId(Long customerId);

    /** Espace client : ses commandes, les plus récentes d'abord. */
    @EntityGraph(attributePaths = "delivery")
    Page<Order> findByCustomerIdOrderByOrderDateDesc(Long customerId, Pageable pageable);

    /** Espace client : une commande n'est visible que si elle lui appartient. */
    Optional<Order> findByIdAndCustomerId(Long id, Long customerId);

    /** Tables occupées par les commandes en cours d'un client (il peut y passer une nouvelle commande). */
    @Query("""
            select distinct o.table.id from Order o
            where o.customer.id = :customerId and o.table is not null and o.status not in :finalStatuses""")
    List<Long> findTableIdsInUseByCustomer(@Param("customerId") Long customerId,
                                           @Param("finalStatuses") Collection<OrderStatus> finalStatuses);

    long countByStatus(OrderStatus status);

    long countByStatusNotIn(Collection<OrderStatus> statuses);

    /** Commandes par statut, les plus anciennes d'abord (ex. file d'attente des commandes à valider). */
    @EntityGraph(attributePaths = "delivery")
    List<Order> findByStatusOrderByOrderDateAsc(OrderStatus status, Pageable pageable);

    /** Mot-clé Top : les 8 dernières commandes. */
    @EntityGraph(attributePaths = "delivery")
    List<Order> findTop8ByOrderByOrderDateDesc();

    /** Commandes en cours (non terminées), les plus anciennes d'abord : vue « cuisine / suivi ». */
    @EntityGraph(attributePaths = "delivery")
    List<Order> findByStatusNotInOrderByOrderDateAsc(Collection<OrderStatus> statuses);

    /** Une autre commande active occupe-t-elle encore cette table ? */
    boolean existsByTableIdAndStatusNotInAndIdNot(Long tableId, Collection<OrderStatus> statuses, Long id);

    /** Dernier numéro de commande attribué pour un préfixe de date (ex. "CMD-261202-"). */
    @Query("select max(o.orderNumber) from Order o where o.orderNumber like concat(:prefix, '%')")
    Optional<String> findLastOrderNumber(@Param("prefix") String prefix);

    // ----------------------------------------------------------------- Agrégations (SUM, COUNT)

    /** Chiffre d'affaires : somme des montants des commandes d'un statut sur la période (null si aucune). */
    @Query("""
            select sum(o.totalAmount) from Order o
            where o.status = :status and o.orderDate >= :start and o.orderDate < :end
            """)
    BigDecimal sumRevenue(@Param("status") OrderStatus status,
                          @Param("start") LocalDateTime start,
                          @Param("end") LocalDateTime end);

    /** Nombre de commandes sur la période, tous statuts si {@code status} est null. */
    @Query("""
            select count(o) from Order o
            where o.orderDate >= :start and o.orderDate < :end
              and (:status is null or o.status = :status)
            """)
    long countInPeriod(@Param("status") OrderStatus status,
                       @Param("start") LocalDateTime start,
                       @Param("end") LocalDateTime end);

    // ----------------------------------------------------------------- GROUP BY : évolution des ventes

    /** Chiffre d'affaires journalier (GROUP BY année, mois, jour). */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.PeriodSalesRow(
                extract(year from o.orderDate), extract(month from o.orderDate), extract(day from o.orderDate),
                count(o), sum(o.totalAmount))
            from Order o
            where o.status = :status and o.orderDate >= :start and o.orderDate < :end
            group by extract(year from o.orderDate), extract(month from o.orderDate), extract(day from o.orderDate)
            """)
    List<PeriodSalesRow> salesByDay(@Param("status") OrderStatus status,
                                    @Param("start") LocalDateTime start,
                                    @Param("end") LocalDateTime end);

    /** Chiffre d'affaires mensuel (GROUP BY année, mois). */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.PeriodSalesRow(
                extract(year from o.orderDate), extract(month from o.orderDate), count(o), sum(o.totalAmount))
            from Order o
            where o.status = :status and o.orderDate >= :start and o.orderDate < :end
            group by extract(year from o.orderDate), extract(month from o.orderDate)
            """)
    List<PeriodSalesRow> salesByMonth(@Param("status") OrderStatus status,
                                      @Param("start") LocalDateTime start,
                                      @Param("end") LocalDateTime end);

    /** Chiffre d'affaires annuel (GROUP BY année) sur tout l'historique. */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.PeriodSalesRow(
                extract(year from o.orderDate), count(o), sum(o.totalAmount))
            from Order o
            where o.status = :status
            group by extract(year from o.orderDate)
            order by extract(year from o.orderDate)
            """)
    List<PeriodSalesRow> salesByYear(@Param("status") OrderStatus status);

    /** Nombre de commandes par statut sur la période. */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.StatusCountRow(o.status, count(o))
            from Order o
            where o.orderDate >= :start and o.orderDate < :end
            group by o.status
            """)
    List<StatusCountRow> countByStatusInPeriod(@Param("start") LocalDateTime start,
                                               @Param("end") LocalDateTime end);

    /** Ventes par type de commande (sur place, à emporter, livraison). */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.TypeSalesRow(o.type, count(o), sum(o.totalAmount))
            from Order o
            where o.status = :status and o.orderDate >= :start and o.orderDate < :end
            group by o.type
            order by sum(o.totalAmount) desc
            """)
    List<TypeSalesRow> salesByType(@Param("status") OrderStatus status,
                                   @Param("start") LocalDateTime start,
                                   @Param("end") LocalDateTime end);

    /** Nombre de commandes par client (jointure Order - Customer, hors statut exclu), du plus fidèle au moins fidèle. */
    @Query("""
            select new com.koulwakel.restaurant.repository.projection.CustomerOrdersRow(
                c.id, c.firstName, c.lastName, count(o), sum(o.totalAmount))
            from Order o join o.customer c
            where o.status <> :excluded and o.orderDate >= :start and o.orderDate < :end
            group by c.id, c.firstName, c.lastName
            order by count(o) desc, sum(o.totalAmount) desc
            """)
    List<CustomerOrdersRow> ordersPerCustomer(@Param("excluded") OrderStatus excluded,
                                              @Param("start") LocalDateTime start,
                                              @Param("end") LocalDateTime end,
                                              Pageable pageable);

    /**
     * Requête SQL native (fonction HOUR de MySQL/MariaDB) : ventes par heure de la journée.
     * Résultat lu au travers d'une projection par interface.
     */
    @Query(value = """
            SELECT HOUR(o.order_date) AS hourOfDay, COUNT(*) AS orderCount, SUM(o.total_amount) AS revenue
            FROM orders o
            WHERE o.status = 'LIVREE' AND o.order_date >= :start AND o.order_date < :end
            GROUP BY HOUR(o.order_date)
            ORDER BY hourOfDay
            """, nativeQuery = true)
    List<HourlySalesView> salesByHourNative(@Param("start") LocalDateTime start,
                                            @Param("end") LocalDateTime end);

    /** Identifiant et statut des commandes en cours : signature légère pour le rafraîchissement automatique. */
    @Query("select o.id, o.status from Order o where o.status not in :statuses order by o.id")
    List<Object[]> findActiveIdsAndStatuses(@Param("statuses") Collection<OrderStatus> statuses);
}
