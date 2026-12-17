package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.menu.DishResponse;
import com.koulwakel.restaurant.dto.site.PopularDish;
import com.koulwakel.restaurant.dto.site.SiteFigures;
import com.koulwakel.restaurant.dto.stats.TopDishResponse;
import com.koulwakel.restaurant.entity.Dish;
import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.repository.DiningTableRepository;
import com.koulwakel.restaurant.repository.DishRepository;
import com.koulwakel.restaurant.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Contenu du site public calculé à partir de la base (plats populaires, chiffres clés). */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SiteService {

    /** Période retenue pour les « plats populaires ». */
    public static final int POPULAR_DAYS = 30;

    private final StatisticsService statisticsService;
    private final DishRepository dishRepository;
    private final DiningTableRepository tableRepository;
    private final OrderRepository orderRepository;

    /**
     * Plats les plus vendus des 30 derniers jours encore disponibles, complétés si besoin par la sélection du chef
     * (plats mis en avant) pour toujours proposer {@code limit} plats.
     */
    public List<PopularDish> popularDishes(int limit) {
        List<TopDishResponse> top = statisticsService.topDishes(DateRange.of(null, null, POPULAR_DAYS), limit * 2);
        Map<Long, Dish> dishes = top.isEmpty() ? Map.of()
                : dishRepository.findByIdIn(top.stream().map(TopDishResponse::dishId).toList()).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));
        List<PopularDish> result = new ArrayList<>();
        Set<Long> used = new HashSet<>();
        for (TopDishResponse row : top) {
            Dish dish = dishes.get(row.dishId());
            if (result.size() < limit && dish != null && dish.isAvailable()) {
                result.add(new PopularDish(DishResponse.from(dish), row.quantitySold()));
                used.add(dish.getId());
            }
        }
        for (Dish dish : dishRepository.findByFeaturedTrueAndAvailableTrueOrderByNameAsc()) {
            if (result.size() < limit && used.add(dish.getId())) {
                result.add(new PopularDish(DishResponse.from(dish), 0));
            }
        }
        return result;
    }

    public SiteFigures figures() {
        return new SiteFigures(
                dishRepository.countByAvailableTrue(),
                tableRepository.countByStatusNot(TableStatus.HORS_SERVICE),
                tableRepository.sumCapacityInService(),
                orderRepository.countByStatus(OrderStatus.LIVREE));
    }
}
