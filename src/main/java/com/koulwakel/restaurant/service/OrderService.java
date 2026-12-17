package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.order.CustomerOrderRequest;
import com.koulwakel.restaurant.dto.order.DeliveryInfoRequest;
import com.koulwakel.restaurant.dto.order.OrderItemRequest;
import com.koulwakel.restaurant.dto.order.OrderRequest;
import com.koulwakel.restaurant.dto.order.OrderResponse;
import com.koulwakel.restaurant.dto.table.DiningTableResponse;
import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.*;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DishRepository;
import com.koulwakel.restaurant.repository.OrderRepository;
import com.koulwakel.restaurant.repository.StockMovementRepository;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.Predicate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Commandes : création, modification tant qu'elle est en attente, cycle de vie des statuts.
 * <p>
 * Effets des changements de statut (dans une seule transaction) :
 * <ul>
 *   <li>CONFIRMEE : déduction des ingrédients (une seule fois, voir {@link StockService#deductForOrder}) ;</li>
 *   <li>EN_LIVRAISON : la livraison passe EN_COURS (un livreur doit être affecté) ;</li>
 *   <li>LIVREE : commande payée, table libérée, livraison terminée, livreur de nouveau disponible ;</li>
 *   <li>ANNULEE : ingrédients réintégrés s'ils avaient été déduits, table et livreur libérés.</li>
 * </ul>
 */
@Service
@Transactional
public class OrderService {

    private static final Set<OrderStatus> FINAL_STATUSES = EnumSet.of(OrderStatus.LIVREE, OrderStatus.ANNULEE);
    private static final DateTimeFormatter NUMBER_DATE = DateTimeFormatter.ofPattern("yyMMdd");

    private final OrderRepository orderRepository;
    private final DishRepository dishRepository;
    private final StockMovementRepository movementRepository;
    private final CustomerService customerService;
    private final DiningTableService tableService;
    private final DeliveryPersonService deliveryPersonService;
    private final StockService stockService;
    private final BigDecimal deliveryFee;

    public OrderService(OrderRepository orderRepository,
                        DishRepository dishRepository,
                        StockMovementRepository movementRepository,
                        CustomerService customerService,
                        DiningTableService tableService,
                        DeliveryPersonService deliveryPersonService,
                        StockService stockService,
                        @Value("${app.delivery.fee:5.00}") BigDecimal deliveryFee) {
        this.orderRepository = orderRepository;
        this.dishRepository = dishRepository;
        this.movementRepository = movementRepository;
        this.customerService = customerService;
        this.tableService = tableService;
        this.deliveryPersonService = deliveryPersonService;
        this.stockService = stockService;
        this.deliveryFee = deliveryFee;
    }

    // ----------------------------------------------------------------- Lecture

    /** Recherche dynamique multicritère (Specification JPA avec jointure sur le client). */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> search(OrderStatus status, OrderType type, LocalDate fromDate, LocalDate toDate,
                                              Long customerId, String query, Pageable pageable) {
        Specification<Order> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (type != null) predicates.add(cb.equal(root.get("type"), type));
            if (fromDate != null) predicates.add(cb.greaterThanOrEqualTo(root.get("orderDate"), fromDate.atStartOfDay()));
            if (toDate != null) predicates.add(cb.lessThan(root.get("orderDate"), toDate.plusDays(1).atStartOfDay()));
            if (customerId != null) predicates.add(cb.equal(root.get("customer").get("id"), customerId));
            String q = blankToNull(query);
            if (q != null) {
                Join<Order, Customer> customer = root.join("customer");
                String pattern = "%" + q.toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("orderNumber")), pattern),
                        cb.like(cb.lower(cb.concat(cb.concat(customer.get("firstName"), " "), customer.get("lastName"))), pattern),
                        cb.like(customer.get("phone"), pattern)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.of(orderRepository.findAll(spec, pageable).map(OrderResponse::from));
    }

    /** Commandes en cours (non livrées, non annulées) : suivi en temps réel côté cuisine/administration. */
    @Transactional(readOnly = true)
    public List<OrderResponse> findActive() {
        return orderRepository.findByStatusNotInOrderByOrderDateAsc(FINAL_STATUSES).stream()
                .map(OrderResponse::from).toList();
    }

    /**
     * Empreinte des commandes en cours (identifiants et statuts) : elle change dès qu'une commande arrive,
     * avance ou se termine. Le tableau des commandes l'interroge pour se rafraîchir sans recharger pour rien.
     */
    @Transactional(readOnly = true)
    public String activeSignature() {
        StringBuilder signature = new StringBuilder();
        for (Object[] row : orderRepository.findActiveIdsAndStatuses(FINAL_STATUSES)) {
            signature.append(row[0]).append(':').append(row[1]).append(';');
        }
        return Integer.toHexString(signature.toString().hashCode()) + "-" + signature.length();
    }

    @Transactional(readOnly = true)
    public OrderResponse findById(Long id) {
        return OrderResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public OrderResponse findByNumber(String orderNumber) {
        return OrderResponse.from(orderRepository.findByOrderNumberIgnoreCase(orderNumber.trim())
                .orElseThrow(() -> new ResourceNotFoundException("Aucune commande avec le numéro " + orderNumber)));
    }

    // ----------------------------------------------------------------- Espace client

    /** Commandes du client connecté uniquement. */
    @Transactional(readOnly = true)
    public PageResponse<OrderResponse> findForCustomer(Long customerId, Pageable pageable) {
        return PageResponse.of(orderRepository.findByCustomerIdOrderByOrderDateDesc(customerId, pageable)
                .map(OrderResponse::from));
    }

    @Transactional(readOnly = true)
    public OrderResponse findForCustomer(Long id, Long customerId) {
        return OrderResponse.from(getCustomerOrder(id, customerId));
    }

    /**
     * Tables proposées à un client pour une commande sur place : les tables libres, et celles qu'il occupe déjà
     * avec une commande en cours (il peut y commander de nouveau).
     */
    @Transactional(readOnly = true)
    public List<DiningTableResponse> findDineInTablesForCustomer(Long customerId) {
        Set<Long> ownTables = new HashSet<>(orderRepository.findTableIdsInUseByCustomer(customerId, FINAL_STATUSES));
        return tableService.findAll(null).stream()
                .filter(t -> t.status() == TableStatus.DISPONIBLE || ownTables.contains(t.id()))
                .toList();
    }

    /**
     * Commande en ligne : le client est toujours celui du compte connecté. Sur place, il ne peut choisir qu'une
     * table libre ou une table qu'il occupe déjà (le personnel, lui, peut ajouter une commande à toute table en service).
     */
    public OrderResponse createForCustomer(Long customerId, CustomerOrderRequest request) {
        if (request.type() == OrderType.SUR_PLACE && request.tableId() != null) {
            DiningTable table = tableService.getEntity(request.tableId());
            if (table.getStatus() == TableStatus.OCCUPEE
                    && !orderRepository.findTableIdsInUseByCustomer(customerId, FINAL_STATUSES).contains(table.getId())) {
                throw new BusinessException("La table n°" + table.getNumber() + " est déjà occupée : choisissez une table libre.");
            }
        }
        return create(new OrderRequest(request.type(), customerId, null, request.items(), request.tableId(),
                request.delivery(), null, request.notes()));
    }

    /** Le client peut annuler sa commande tant que le restaurant ne l'a pas confirmée. */
    public OrderResponse cancelForCustomer(Long id, Long customerId) {
        Order order = getCustomerOrder(id, customerId);
        if (order.getStatus() != OrderStatus.EN_ATTENTE) {
            throw new BusinessException("La commande " + order.getOrderNumber() + " est « " + order.getStatus().getLabel()
                    + " » : elle ne peut plus être annulée en ligne, contactez le restaurant.");
        }
        return changeStatus(id, OrderStatus.ANNULEE);
    }

    private Order getCustomerOrder(Long id, Long customerId) {
        return orderRepository.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable parmi vos commandes (id = " + id + ")"));
    }

    // ----------------------------------------------------------------- Écriture

    public OrderResponse create(OrderRequest request) {
        Customer customer = resolveCustomer(request);
        Order order = Order.builder()
                .orderNumber(nextOrderNumber())
                .orderDate(LocalDateTime.now())
                .type(request.type())
                .status(OrderStatus.EN_ATTENTE)
                .paymentMethod(resolvePaymentMethod(request))
                .customer(customer)
                .notes(blankToNull(request.notes()))
                .build();
        applyItems(order, request.items());
        applyTypeDetails(order, request, customer);
        order.setTotalAmount(order.computeTotal());
        return OrderResponse.from(orderRepository.save(order));
    }

    /** Modification complète (plats, type, client...) possible uniquement tant que la commande est en attente. */
    public OrderResponse update(Long id, OrderRequest request) {
        Order order = getEntity(id);
        if (order.getStatus() != OrderStatus.EN_ATTENTE) {
            throw new BusinessException("La commande " + order.getOrderNumber() + " est « " + order.getStatus().getLabel()
                    + " » : seule une commande en attente peut être modifiée.");
        }
        Customer customer = resolveCustomer(request);
        order.setCustomer(customer);
        order.setPaymentMethod(resolvePaymentMethod(request));
        order.setNotes(blankToNull(request.notes()));

        if (order.getType() == OrderType.SUR_PLACE && request.type() != OrderType.SUR_PLACE) {
            releaseTable(order);
            order.setTable(null);
        }
        if (order.getType() == OrderType.LIVRAISON && request.type() != OrderType.LIVRAISON) {
            order.setDelivery(null); // orphanRemoval supprime la livraison
        }
        order.setType(request.type());

        order.getItems().clear();
        applyItems(order, request.items());
        applyTypeDetails(order, request, customer);
        order.setTotalAmount(order.computeTotal());
        return OrderResponse.from(order);
    }

    /** Change le statut en respectant le cycle de vie (voir {@link OrderStatus#allowedTransitions()}). */
    public OrderResponse changeStatus(Long id, OrderStatus target) {
        Order order = getEntity(id);
        OrderStatus current = order.getStatus();
        if (current == target) {
            return OrderResponse.from(order);
        }
        if (!current.canTransitionTo(target, order.getType())) {
            throw new BusinessException("Passage impossible de « " + current.getLabel() + " » à « " + target.getLabel()
                    + " » pour une commande " + order.getType().getLabel().toLowerCase() + ".");
        }
        Delivery delivery = order.getDelivery();
        switch (target) {
            case CONFIRMEE -> stockService.deductForOrder(order);
            case EN_LIVRAISON -> {
                if (delivery == null || delivery.getDeliveryPerson() == null) {
                    throw new BusinessException("Affectez un livreur à la commande avant son départ en livraison.");
                }
                delivery.setStatus(DeliveryStatus.EN_COURS);
            }
            case LIVREE -> {
                order.setPaid(true);
                releaseTable(order);
                if (delivery != null) {
                    delivery.setStatus(DeliveryStatus.LIVREE);
                    delivery.setDeliveredAt(LocalDateTime.now());
                    deliveryPersonService.releaseIfIdle(delivery);
                }
            }
            case ANNULEE -> {
                stockService.restoreForOrder(order);
                releaseTable(order);
                if (delivery != null) {
                    delivery.setStatus(DeliveryStatus.ECHOUEE);
                    deliveryPersonService.releaseIfIdle(delivery);
                }
            }
            default -> {
                // EN_PREPARATION, PRETE : pas d'effet de bord
            }
        }
        order.setStatus(target);
        return OrderResponse.from(order);
    }

    /**
     * Livraison échouée (client absent, adresse introuvable...) : la commande est annulée mais
     * les ingrédients ne sont PAS réintégrés, les plats ayant été préparés.
     */
    OrderResponse markDeliveryFailed(Order order, String reason) {
        Delivery delivery = order.getDelivery();
        delivery.setStatus(DeliveryStatus.ECHOUEE);
        deliveryPersonService.releaseIfIdle(delivery);
        String note = "Livraison échouée" + (blankToNull(reason) != null ? " : " + reason.trim() : "");
        order.setNotes(order.getNotes() == null ? note : order.getNotes() + " | " + note);
        order.setStatus(OrderStatus.ANNULEE);
        return OrderResponse.from(order);
    }

    /**
     * Suppression réservée aux commandes en attente ou annulées (les autres font partie du chiffre d'affaires).
     * Les mouvements de stock liés sont conservés, seul leur lien vers la commande est retiré.
     */
    public void delete(Long id) {
        Order order = getEntity(id);
        if (order.getStatus() != OrderStatus.EN_ATTENTE && order.getStatus() != OrderStatus.ANNULEE) {
            throw new BusinessException("La commande " + order.getOrderNumber() + " est « " + order.getStatus().getLabel()
                    + " » : annulez-la avant de la supprimer.");
        }
        releaseTable(order);
        if (order.getDelivery() != null) {
            deliveryPersonService.releaseIfIdle(order.getDelivery());
        }
        movementRepository.detachFromOrder(id);
        orderRepository.delete(order);
    }

    Order getEntity(Long id) {
        return orderRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Commande", id));
    }

    // ----------------------------------------------------------------- Règles

    private Customer resolveCustomer(OrderRequest request) {
        if (request.customerId() != null) {
            return customerService.getEntity(request.customerId());
        }
        if (request.customer() != null) {
            return customerService.findOrCreate(request.customer());
        }
        throw new BusinessException("Indiquez un client existant (customerId) ou ses coordonnées (customer).");
    }

    /** Paiement simulé : à la livraison pour une livraison, sur place sinon. */
    private PaymentMethod resolvePaymentMethod(OrderRequest request) {
        PaymentMethod expected = request.type() == OrderType.LIVRAISON ? PaymentMethod.A_LA_LIVRAISON : PaymentMethod.SUR_PLACE;
        if (request.paymentMethod() != null && request.paymentMethod() != expected) {
            throw new BusinessException("Mode de paiement incompatible : pour une commande "
                    + request.type().getLabel().toLowerCase() + ", le paiement se fait « " + expected.getLabel() + " ».");
        }
        return expected;
    }

    /** Ajoute les lignes (quantités cumulées si un plat apparaît deux fois) au prix actuel du plat. */
    private void applyItems(Order order, List<OrderItemRequest> items) {
        Map<Long, Integer> quantities = new LinkedHashMap<>();
        items.forEach(item -> quantities.merge(item.dishId(), item.quantity(), Integer::sum));
        quantities.forEach((dishId, quantity) -> {
            Dish dish = dishRepository.findById(dishId).orElseThrow(() -> new ResourceNotFoundException("Plat", dishId));
            if (!dish.isAvailable()) {
                throw new BusinessException("Le plat « " + dish.getName() + " » n'est pas disponible actuellement.");
            }
            order.addItem(dish, quantity);
        });
    }

    private void applyTypeDetails(Order order, OrderRequest request, Customer customer) {
        switch (request.type()) {
            case SUR_PLACE -> {
                if (request.tableId() == null) {
                    throw new BusinessException("Choisissez une table pour une commande sur place.");
                }
                DiningTable table = tableService.getEntity(request.tableId());
                if (table.getStatus() == TableStatus.HORS_SERVICE) {
                    throw new BusinessException("La table n°" + table.getNumber() + " est hors service.");
                }
                if (order.getTable() != null && !order.getTable().getId().equals(table.getId())) {
                    releaseTable(order);
                }
                table.setStatus(TableStatus.OCCUPEE);
                order.setTable(table);
            }
            case LIVRAISON -> {
                DeliveryInfoRequest info = request.delivery();
                if (info == null) {
                    throw new BusinessException("L'adresse et le téléphone de livraison sont obligatoires.");
                }
                Delivery delivery = order.getDelivery() != null ? order.getDelivery()
                        : Delivery.builder().status(DeliveryStatus.EN_ATTENTE).build();
                delivery.setContactName(info.contactName() != null && !info.contactName().isBlank()
                        ? info.contactName().trim() : customer.getFullName());
                delivery.setAddress(info.address().trim());
                delivery.setContactPhone(info.contactPhone().trim());
                delivery.setInstructions(blankToNull(info.instructions()));
                delivery.setDeliveryFee(deliveryFee);
                order.setDelivery(delivery);
                if (customer.getAddress() == null) {
                    customer.setAddress(info.address().trim());
                }
            }
            case A_EMPORTER -> {
                // ni table ni livraison
            }
        }
    }

    /** Libère la table si plus aucune autre commande active ne l'occupe. */
    private void releaseTable(Order order) {
        DiningTable table = order.getTable();
        if (table == null || table.getStatus() != TableStatus.OCCUPEE) {
            return;
        }
        boolean stillUsed = order.getId() != null
                && orderRepository.existsByTableIdAndStatusNotInAndIdNot(table.getId(), FINAL_STATUSES, order.getId());
        if (!stillUsed) {
            table.setStatus(TableStatus.DISPONIBLE);
        }
    }

    /** Numéro lisible et unique : CMD-AAMMJJ-NNN (séquence journalière). */
    private String nextOrderNumber() {
        String prefix = "CMD-" + LocalDate.now().format(NUMBER_DATE) + "-";
        int next = orderRepository.findLastOrderNumber(prefix)
                .map(last -> Integer.parseInt(last.substring(prefix.length())) + 1)
                .orElse(1);
        return prefix + String.format("%03d", next);
    }
}
