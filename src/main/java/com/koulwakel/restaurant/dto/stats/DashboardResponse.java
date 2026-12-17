package com.koulwakel.restaurant.dto.stats;

import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.dto.stock.IngredientResponse;
import com.koulwakel.restaurant.dto.table.ReservationResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Tableau de bord administrateur : tous les indicateurs sont calculés à partir de la base. */
public record DashboardResponse(
        LocalDateTime generatedAt,
        BigDecimal todayRevenue,
        long todayOrders,
        BigDecimal monthRevenue,
        long monthDeliveredOrders,
        Double monthGrowthPercent,
        BigDecimal monthAverageBasket,
        long pendingOrders,
        long activeOrders,
        long todayReservations,
        long totalCustomers,
        long lowStockCount,
        BigDecimal stockValue,
        List<SalesPointResponse> last30Days,
        List<SalesPointResponse> last12Months,
        List<TopDishResponse> topDishes,
        List<IngredientResponse> lowStockIngredients,
        List<OrderResponse> pendingOrderList,
        List<ReservationResponse> todayReservationList,
        List<OrderResponse> recentOrders) {
}
