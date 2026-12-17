package com.koulwakel.restaurant.entity;

import com.koulwakel.restaurant.entity.enums.OrderStatus;
import com.koulwakel.restaurant.entity.enums.OrderType;
import com.koulwakel.restaurant.entity.enums.PaymentMethod;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Commande client (sur place, à emporter ou livraison).
 * Table "orders" car ORDER est un mot réservé SQL.
 */
@Entity
@Table(name = "orders", indexes = {
        @Index(name = "idx_order_date", columnList = "order_date"),
        @Index(name = "idx_order_status", columnList = "status")
})
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, unique = true, length = 20)
    private String orderNumber;

    @Column(name = "order_date", nullable = false)
    private LocalDateTime orderDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderType type;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OrderStatus status = OrderStatus.EN_ATTENTE;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 20)
    private PaymentMethod paymentMethod;

    @Builder.Default
    @Column(nullable = false)
    private boolean paid = false;

    @Column(length = 500)
    private String notes;

    /** Montant figé à la validation (les prix des plats peuvent évoluer ensuite). */
    @Builder.Default
    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount = BigDecimal.ZERO;

    /** Empêche la double déduction des ingrédients lors des changements de statut. */
    @Builder.Default
    @Column(name = "stock_deducted", nullable = false)
    private boolean stockDeducted = false;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    /** Uniquement pour les commandes sur place. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "table_id")
    private DiningTable table;

    @Builder.Default
    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    /** Uniquement pour les commandes en livraison. */
    @OneToOne(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private Delivery delivery;

    @PrePersist
    void onCreate() {
        if (orderDate == null) orderDate = LocalDateTime.now();
    }

    public void addItem(Dish dish, int quantity) {
        items.add(OrderItem.builder()
                .order(this).dish(dish).quantity(quantity).unitPrice(dish.getPrice()).build());
    }

    /** Maintient les deux côtés de la relation bidirectionnelle OneToOne. */
    public void setDelivery(Delivery delivery) {
        this.delivery = delivery;
        if (delivery != null) delivery.setOrder(this);
    }

    /** Recalcule le total à partir des lignes (+ frais de livraison éventuels). */
    public BigDecimal computeTotal() {
        BigDecimal total = items.stream().map(OrderItem::getLineTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (delivery != null && delivery.getDeliveryFee() != null) total = total.add(delivery.getDeliveryFee());
        return total.setScale(2, RoundingMode.HALF_UP);
    }
}
