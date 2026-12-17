package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.DiningTable;
import com.koulwakel.restaurant.entity.enums.ReservationStatus;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;

@Repository
public interface DiningTableRepository extends JpaRepository<DiningTable, Long> {

    boolean existsByNumber(int number);

    boolean existsByNumberAndIdNot(int number, Long id);

    List<DiningTable> findAllByOrderByNumberAsc();

    List<DiningTable> findByStatusOrderByNumberAsc(TableStatus status);

    long countByStatusNot(TableStatus status);

    /** Nombre de couverts des tables en service. */
    @Query("select coalesce(sum(t.capacity), 0) from DiningTable t "
            + "where t.status <> com.koulwakel.restaurant.entity.enums.TableStatus.HORS_SERVICE")
    long sumCapacityInService();

    /**
     * Tables pouvant accueillir {@code partySize} personnes et sans réservation active qui chevauche
     * le créneau ]from, to[ (sous-requête NOT IN). Les plus petites tables sont proposées d'abord.
     */
    @Query("""
            select t from DiningTable t
            where t.capacity >= :partySize
              and t.status <> com.koulwakel.restaurant.entity.enums.TableStatus.HORS_SERVICE
              and t.id not in (
                  select r.table.id from Reservation r
                  where r.reservationDate = :date
                    and r.status in :activeStatuses
                    and r.reservationTime > :from and r.reservationTime < :to)
            order by t.capacity, t.number
            """)
    List<DiningTable> findAvailableTables(@Param("date") LocalDate date,
                                          @Param("from") LocalTime from,
                                          @Param("to") LocalTime to,
                                          @Param("partySize") int partySize,
                                          @Param("activeStatuses") Collection<ReservationStatus> activeStatuses);
}
