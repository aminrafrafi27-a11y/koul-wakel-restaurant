package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.cart.Cart;
import com.koulwakel.restaurant.dto.cart.CartLine;
import com.koulwakel.restaurant.dto.cart.CartView;
import com.koulwakel.restaurant.dto.cart.CheckoutForm;
import com.koulwakel.restaurant.dto.order.CustomerOrderRequest;
import com.koulwakel.restaurant.dto.order.DeliveryInfoRequest;
import com.koulwakel.restaurant.dto.order.OrderItemRequest;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.entity.Dish;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DishRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Panier du site : contrôle des ajouts (plat existant et disponible, quantités bornées), calcul des montants
 * à partir des prix actuels en base, puis transformation en commande au nom du client connecté.
 * Le panier lui-même ({@link Cart}) est conservé dans la session HTTP par la couche web.
 */
@Service
public class CartService {

    private final DishRepository dishRepository;
    private final OrderService orderService;
    private final BigDecimal deliveryFee;

    public CartService(DishRepository dishRepository, OrderService orderService,
                       @Value("${app.delivery.fee:5.00}") BigDecimal deliveryFee) {
        this.dishRepository = dishRepository;
        this.orderService = orderService;
        this.deliveryFee = deliveryFee;
    }

    public BigDecimal getDeliveryFee() {
        return deliveryFee;
    }

    /**
     * Panier à afficher. Les plats supprimés de la carte depuis leur ajout sont retirés ; ceux devenus
     * indisponibles restent affichés (signalés) mais ne sont pas comptés dans le total.
     */
    public CartView view(Cart cart) {
        if (cart == null || cart.isEmpty()) {
            return new CartView(List.of(), 0, BigDecimal.ZERO, deliveryFee, false, 0);
        }
        Map<Long, Dish> dishes = dishRepository.findByIdIn(cart.getItems().keySet()).stream()
                .collect(Collectors.toMap(Dish::getId, Function.identity()));
        new ArrayList<>(cart.getItems().keySet()).stream()
                .filter(id -> !dishes.containsKey(id))
                .forEach(cart::remove);

        List<CartLine> lines = new ArrayList<>();
        BigDecimal subtotal = BigDecimal.ZERO;
        boolean hasUnavailable = false;
        int preparationTime = 0;
        for (Map.Entry<Long, Integer> entry : cart.getItems().entrySet()) {
            Dish dish = dishes.get(entry.getKey());
            int quantity = entry.getValue();
            BigDecimal lineTotal = dish.getPrice().multiply(BigDecimal.valueOf(quantity));
            lines.add(new CartLine(dish.getId(), dish.getName(), dish.getImageUrl(), dish.getCategory().getName(),
                    dish.getPreparationTime(), dish.getPrice(), quantity, lineTotal, dish.isAvailable()));
            if (dish.isAvailable()) {
                subtotal = subtotal.add(lineTotal);
                preparationTime = Math.max(preparationTime, dish.getPreparationTime());
            } else {
                hasUnavailable = true;
            }
        }
        return new CartView(List.copyOf(lines), cart.getCount(), subtotal, deliveryFee, hasUnavailable, preparationTime);
    }

    /** Ajoute {@code quantity} portions d'un plat disponible ; renvoie le message à afficher. */
    public String add(Cart cart, Long dishId, int quantity) {
        Dish dish = getDish(dishId);
        if (!dish.isAvailable()) {
            throw new BusinessException("Le plat « " + dish.getName() + " » n'est pas disponible actuellement.");
        }
        if (quantity < 1) {
            throw new InvalidRequestException("La quantité doit être d'au moins 1.");
        }
        if (!cart.contains(dishId) && cart.getLineCount() >= Cart.MAX_LINES) {
            throw new BusinessException("Votre panier contient déjà " + Cart.MAX_LINES
                    + " plats différents : validez cette commande avant d'en ajouter d'autres.");
        }
        int newQuantity = cart.quantityOf(dishId) + quantity;
        if (newQuantity > Cart.MAX_QUANTITY_PER_DISH) {
            throw new BusinessException(Cart.MAX_QUANTITY_PER_DISH + " portions maximum par plat"
                    + " (vous en avez déjà " + cart.quantityOf(dishId) + ") : pour un groupe, contactez-nous.");
        }
        cart.put(dishId, newQuantity);
        return "« " + dish.getName() + " » ajouté à votre panier" + (quantity > 1 ? " (×" + quantity + ")" : "") + ".";
    }

    /** Nouvelle quantité d'un plat du panier (0 le retire). Une hausse n'est possible que si le plat est disponible. */
    public String update(Cart cart, Long dishId, int quantity) {
        if (!cart.contains(dishId)) {
            throw new ResourceNotFoundException("Ce plat n'est plus dans votre panier.");
        }
        if (quantity <= 0) {
            return remove(cart, dishId);
        }
        if (quantity > Cart.MAX_QUANTITY_PER_DISH) {
            throw new BusinessException(Cart.MAX_QUANTITY_PER_DISH + " portions maximum par plat : pour un groupe, contactez-nous.");
        }
        Dish dish = getDish(dishId);
        if (!dish.isAvailable() && quantity > cart.quantityOf(dishId)) {
            throw new BusinessException("Le plat « " + dish.getName() + " » n'est pas disponible actuellement.");
        }
        cart.put(dishId, quantity);
        return "Quantité de « " + dish.getName() + " » mise à jour.";
    }

    public String remove(Cart cart, Long dishId) {
        String name = dishRepository.findById(dishId).map(Dish::getName).orElse("Plat");
        cart.remove(dishId);
        return "« " + name + " » retiré du panier.";
    }

    /**
     * Transforme le panier en commande au nom du client connecté (prix et disponibilités vérifiés de nouveau
     * par OrderService), puis vide le panier. En cas de refus, le panier est conservé.
     */
    public OrderResponse checkout(Cart cart, Long customerId, CheckoutForm form) {
        CartView view = view(cart);
        if (view.isEmpty()) {
            throw new BusinessException("Votre panier est vide : ajoutez des plats depuis la carte.");
        }
        if (view.hasUnavailable()) {
            throw new BusinessException("Certains plats de votre panier ne sont plus disponibles : retirez-les avant de commander.");
        }
        List<OrderItemRequest> items = cart.getItems().entrySet().stream()
                .map(e -> new OrderItemRequest(e.getKey(), e.getValue()))
                .toList();
        DeliveryInfoRequest delivery = form.getType() == OrderType.LIVRAISON
                ? new DeliveryInfoRequest(blankToNull(form.getContactName()), form.getAddress(), form.getContactPhone(),
                blankToNull(form.getInstructions()))
                : null;
        Long tableId = form.getType() == OrderType.SUR_PLACE ? form.getTableId() : null;
        OrderResponse order = orderService.createForCustomer(customerId,
                new CustomerOrderRequest(form.getType(), items, tableId, delivery, blankToNull(form.getNotes())));
        cart.clear();
        return order;
    }

    private Dish getDish(Long dishId) {
        return dishRepository.findById(dishId).orElseThrow(() -> new ResourceNotFoundException("Plat", dishId));
    }
}
