package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Objets métier prêts à l'emploi pour les tests unitaires des services (aucune base de données). */
final class Fixtures {

    private Fixtures() {
    }

    static Customer customer(long id) {
        return Customer.builder().id(id).firstName("Yasmine").lastName("Trabelsi")
                .email("yasmine.trabelsi@example.com").phone("+216 98 000 111").build();
    }

    static Category category(long id, String name) {
        return Category.builder().id(id).name(name).build();
    }

    static Dish dish(long id, String name, String price) {
        return Dish.builder().id(id).name(name).price(new BigDecimal(price)).preparationTime(15).available(true).build();
    }

    static Ingredient ingredient(long id, String name, String stock) {
        return Ingredient.builder().id(id).name(name).unit(MeasurementUnit.KG)
                .quantityInStock(new BigDecimal(stock)).minimumThreshold(BigDecimal.ONE)
                .unitPrice(new BigDecimal("4.500")).build();
    }

    /** Ajoute une ligne de recette : {@code quantity} de l'ingrédient pour une portion du plat. */
    static void recipe(Dish dish, Ingredient ingredient, String quantity) {
        dish.getIngredients().add(DishIngredient.builder().dish(dish).ingredient(ingredient)
                .quantityRequired(new BigDecimal(quantity)).build());
    }

    static DiningTable table(long id, int number, int capacity, TableStatus status) {
        return DiningTable.builder().id(id).number(number).capacity(capacity).location("Salle").status(status).build();
    }

    static DeliveryPerson courier(long id, String firstName, boolean available, DeliveryPersonStatus status) {
        return DeliveryPerson.builder().id(id).firstName(firstName).lastName("Mansour").phone("+216 22 100 200")
                .email(firstName.toLowerCase() + "@example.com").available(available).status(status).build();
    }

    static Order order(long id, OrderType type, OrderStatus status, Customer customer) {
        return Order.builder().id(id).orderNumber("CMD-261203-%03d".formatted(id)).orderDate(LocalDateTime.now())
                .type(type).status(status)
                .paymentMethod(type == OrderType.LIVRAISON ? PaymentMethod.A_LA_LIVRAISON : PaymentMethod.SUR_PLACE)
                .customer(customer).build();
    }

    /** Livraison rattachée à la commande (les deux côtés de la relation). */
    static Delivery delivery(long id, Order order, DeliveryStatus status, DeliveryPerson courier) {
        Delivery delivery = Delivery.builder().id(id).address("45 avenue Habib Bourguiba, La Marsa")
                .contactPhone("+216 98 234 511").deliveryFee(new BigDecimal("5.00")).status(status)
                .deliveryPerson(courier).build();
        order.setDelivery(delivery);
        return delivery;
    }
}
