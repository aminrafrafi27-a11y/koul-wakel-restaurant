package com.koulwakel.restaurant.config;

import com.koulwakel.restaurant.entity.*;
import com.koulwakel.restaurant.entity.enums.*;
import com.koulwakel.restaurant.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Initialise les rôles, les comptes de démonstration et un jeu de données réaliste
 * (carte, tables, clients, réservations, commandes, livraisons, stock).
 * <p>
 * Les rôles et comptes sont créés s'ils n'existent pas. Le reste des données n'est inséré
 * que si la base ne contient encore aucun plat. Les dates sont relatives au jour du lancement :
 * le tableau de bord n'est donc jamais vide.
 * Désactivable avec {@code app.demo-data.enabled=false}.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class DataInitializer implements CommandLineRunner {

    private static final DateTimeFormatter REF_DATE = DateTimeFormatter.ofPattern("yyMMdd");
    private static final BigDecimal DELIVERY_FEE = new BigDecimal("5.00");

    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;
    private final CategoryRepository categoryRepository;
    private final DishRepository dishRepository;
    private final IngredientRepository ingredientRepository;
    private final StockMovementRepository stockMovementRepository;
    private final DiningTableRepository diningTableRepository;
    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;
    private final DeliveryPersonRepository deliveryPersonRepository;
    private final PasswordEncoder passwordEncoder;

    /** Générateur à graine fixe : mêmes données à chaque initialisation. */
    private final Random random = new Random(42);

    @Override
    @Transactional
    public void run(String... args) {
        initRoles();
        Map<String, User> users = initUsers();
        if (dishRepository.count() > 0) {
            log.info("Données de démonstration déjà présentes : initialisation ignorée.");
            return;
        }
        log.info("Insertion des données de démonstration...");
        Map<String, Ingredient> ingredients = initIngredients();
        List<Dish> dishes = initMenu(ingredients);
        List<DiningTable> tables = initTables();
        List<Customer> customers = initCustomers(users.get("client"));
        List<DeliveryPerson> deliveryPersons = initDeliveryPersons(users.get("livreur"));
        initReservations(customers, tables);
        List<Order> orders = initOrders(dishes, customers, tables, deliveryPersons);
        initStock(ingredients, orders);
        log.info("Données de démonstration insérées : {} plats, {} commandes, {} réservations.",
                dishes.size(), orders.size(), reservationRepository.count());
    }

    // ------------------------------------------------------------------ Sécurité

    private void initRoles() {
        for (RoleName name : RoleName.values()) {
            if (roleRepository.findByName(name).isEmpty()) {
                roleRepository.save(new Role(name));
            }
        }
    }

    private Map<String, User> initUsers() {
        Map<String, User> users = new HashMap<>();
        users.put("admin", createUser("admin", "admin123", "admin@koulwakel.tn", "Administrateur", RoleName.ADMIN));
        users.put("staff", createUser("staff", "staff123", "staff@koulwakel.tn", "Nadia Personnel", RoleName.STAFF));
        users.put("livreur", createUser("livreur", "livreur123", "sami.ayari@koulwakel.tn", "Sami Ayari", RoleName.DELIVERY_PERSON));
        users.put("client", createUser("client", "client123", "yasmine.trabelsi@example.com", "Yasmine Trabelsi", RoleName.CUSTOMER));
        return users;
    }

    private User createUser(String username, String rawPassword, String email, String fullName, RoleName roleName) {
        return userRepository.findByUsername(username).orElseGet(() -> {
            Role role = roleRepository.findByName(roleName).orElseThrow();
            User user = User.builder()
                    .username(username)
                    .password(passwordEncoder.encode(rawPassword))
                    .email(email)
                    .fullName(fullName)
                    .enabled(true)
                    .roles(new HashSet<>(Set.of(role)))
                    .build();
            log.info("Compte de démonstration créé : {} ({})", username, roleName);
            return userRepository.save(user);
        });
    }

    // ------------------------------------------------------------------ Stock

    /** Quantité finale souhaitée par ingrédient (certaines sous le seuil pour illustrer les alertes). */
    private final Map<String, BigDecimal> targetStock = new LinkedHashMap<>();

    private Map<String, Ingredient> initIngredients() {
        Map<String, Ingredient> map = new LinkedHashMap<>();
        ingredient(map, "Farine", MeasurementUnit.KG, 10, 1.2, "Moulins du Nord", 25);
        ingredient(map, "Tomates", MeasurementUnit.KG, 8, 2.5, "Marché Central", 6);
        ingredient(map, "Mozzarella", MeasurementUnit.KG, 5, 22, "Fromagerie de Béja", 9);
        ingredient(map, "Basilic frais", MeasurementUnit.KG, 0.5, 30, "Ferme Bio Zaghouan", 0.4);
        ingredient(map, "Bœuf", MeasurementUnit.KG, 8, 38, "Boucherie El Manar", 14);
        ingredient(map, "Poulet", MeasurementUnit.KG, 10, 14, "Volailles du Cap Bon", 18);
        ingredient(map, "Saumon", MeasurementUnit.KG, 4, 65, "Marée Fraîche", 3);
        ingredient(map, "Crevettes", MeasurementUnit.KG, 3, 55, "Marée Fraîche", 6);
        ingredient(map, "Pâtes", MeasurementUnit.KG, 8, 4.5, "Moulins du Nord", 20);
        ingredient(map, "Riz basmati", MeasurementUnit.KG, 8, 3.8, "Épicerie Centrale", 15);
        ingredient(map, "Pain burger", MeasurementUnit.PIECE, 30, 0.6, "Boulangerie Le Fournil", 45);
        ingredient(map, "Salade", MeasurementUnit.KG, 4, 3.5, "Marché Central", 7);
        ingredient(map, "Parmesan", MeasurementUnit.KG, 2, 48, "Fromagerie de Béja", 3.5);
        ingredient(map, "Crème fraîche", MeasurementUnit.L, 4, 9, "Laiterie du Sahel", 6);
        ingredient(map, "Lait", MeasurementUnit.L, 10, 1.4, "Laiterie du Sahel", 8);
        ingredient(map, "Œufs", MeasurementUnit.PIECE, 60, 0.35, "Ferme Bio Zaghouan", 150);
        ingredient(map, "Mascarpone", MeasurementUnit.KG, 2, 28, "Fromagerie de Béja", 4);
        ingredient(map, "Fraises", MeasurementUnit.KG, 3, 8, "Marché Central", 5);
        ingredient(map, "Chocolat noir", MeasurementUnit.KG, 2, 32, "Épicerie Centrale", 4);
        ingredient(map, "Café en grains", MeasurementUnit.KG, 2, 45, "Torréfaction Médina", 1.5);
        ingredient(map, "Oranges", MeasurementUnit.KG, 10, 2.2, "Marché Central", 22);
        ingredient(map, "Pommes de terre", MeasurementUnit.KG, 15, 1.6, "Marché Central", 30);
        ingredient(map, "Huile d'olive", MeasurementUnit.L, 5, 14, "Huilerie de Sfax", 12);
        ingredient(map, "Citrons", MeasurementUnit.KG, 3, 3, "Marché Central", 5);
        ingredient(map, "Sucre", MeasurementUnit.KG, 5, 2, "Épicerie Centrale", 12);
        ingredient(map, "Épices curry", MeasurementUnit.KG, 0.5, 40, "Épicerie Centrale", 1.2);
        ingredient(map, "Thé noir", MeasurementUnit.KG, 0.5, 35, "Épicerie Centrale", 0.9);
        ingredientRepository.saveAll(map.values());
        return map;
    }

    private void ingredient(Map<String, Ingredient> map, String name, MeasurementUnit unit, double threshold,
                            double unitPrice, String supplier, double target) {
        map.put(name, Ingredient.builder()
                .name(name).unit(unit)
                .quantityInStock(bd(target))
                .minimumThreshold(bd(threshold))
                .unitPrice(bd(unitPrice))
                .supplier(supplier)
                .build());
        targetStock.put(name, bd(target));
    }

    /**
     * Historique de stock cohérent : stock initial + réapprovisionnement - sorties liées aux commandes
     * - pertes = quantité actuelle de chaque ingrédient.
     */
    private void initStock(Map<String, Ingredient> ingredients, List<Order> orders) {
        Map<Ingredient, BigDecimal> consumption = new HashMap<>();
        List<StockMovement> movements = new ArrayList<>();

        for (Order order : orders) {
            if (!order.isStockDeducted()) continue;
            for (Map.Entry<Ingredient, BigDecimal> e : requiredIngredients(order).entrySet()) {
                consumption.merge(e.getKey(), e.getValue(), BigDecimal::add);
                movements.add(StockMovement.builder()
                        .ingredient(e.getKey()).type(MovementType.SORTIE).quantity(e.getValue())
                        .reason("Commande " + order.getOrderNumber())
                        .movementDate(order.getOrderDate().plusMinutes(5))
                        .order(order)
                        .build());
            }
        }

        LocalDateTime start = LocalDate.now().minusDays(61).atTime(8, 0);
        LocalDateTime restock = LocalDate.now().minusDays(30).atTime(8, 30);
        Ingredient tomatoes = ingredients.get("Tomates");
        BigDecimal tomatoLoss = bd(1.5);

        for (Ingredient ing : ingredients.values()) {
            BigDecimal used = consumption.getOrDefault(ing, BigDecimal.ZERO);
            BigDecimal loss = ing == tomatoes ? tomatoLoss : BigDecimal.ZERO;
            BigDecimal restockQty = used.multiply(bd(0.4)).setScale(3, RoundingMode.HALF_UP);
            BigDecimal initialQty = targetStock.get(ing.getName()).add(used).add(loss).subtract(restockQty);

            movements.add(StockMovement.builder().ingredient(ing).type(MovementType.ENTREE)
                    .quantity(initialQty).reason("Stock initial").movementDate(start).build());
            if (restockQty.signum() > 0) {
                movements.add(StockMovement.builder().ingredient(ing).type(MovementType.ENTREE)
                        .quantity(restockQty).reason("Livraison fournisseur " + ing.getSupplier())
                        .movementDate(restock).build());
            }
        }
        movements.add(StockMovement.builder().ingredient(tomatoes).type(MovementType.SORTIE)
                .quantity(tomatoLoss).reason("Perte : produits abîmés")
                .movementDate(LocalDate.now().minusDays(3).atTime(9, 15)).build());

        movements.sort(Comparator.comparing(StockMovement::getMovementDate));
        stockMovementRepository.saveAll(movements);
    }

    /** Quantité de chaque ingrédient consommée par une commande (recette x quantité commandée). */
    private Map<Ingredient, BigDecimal> requiredIngredients(Order order) {
        Map<Ingredient, BigDecimal> needs = new LinkedHashMap<>();
        for (OrderItem item : order.getItems()) {
            for (DishIngredient di : item.getDish().getIngredients()) {
                needs.merge(di.getIngredient(),
                        di.getQuantityRequired().multiply(BigDecimal.valueOf(item.getQuantity())), BigDecimal::add);
            }
        }
        return needs;
    }

    // ------------------------------------------------------------------ Carte

    private List<Dish> initMenu(Map<String, Ingredient> ing) {
        Category entrees = category("Entrées", "Pour commencer, ou à partager au milieu de la table.", "bruschetta", 1);
        Category plats = category("Plats", "Viande, poisson ou poulet, cuits à la commande.", "entrecote", 2);
        Category pizzas = category("Pizzas & pâtes", "Pâte à pizza maison et pâtes fraîches.", "pizza-margherita", 3);
        Category burgers = category("Burgers", "Pain du boulanger, viande hachée sur place, frites maison.", "burger-maison", 4);
        Category desserts = category("Desserts", "Faits maison chaque matin.", "tiramisu", 5);
        Category boissons = category("Boissons", "Jus pressés, boissons fraîches et café.", "mocktail", 6);
        categoryRepository.saveAll(List.of(entrees, plats, pizzas, burgers, desserts, boissons));

        List<Dish> d = new ArrayList<>();
        d.add(dish(entrees, "Bruschetta", "Pain grillé à l'huile d'olive, tomates fraîches, ail et basilic.", 14.5, "bruschetta", 10, false, ing,
                "Farine", 0.1, "Tomates", 0.12, "Basilic frais", 0.005, "Huile d'olive", 0.02));
        d.add(dish(entrees, "César poulet", "Romaine croquante, poulet grillé, copeaux de parmesan, croûtons et sauce César.", 22, "salade-cesar", 15, true, ing,
                "Salade", 0.15, "Poulet", 0.12, "Parmesan", 0.02, "Œufs", 1));
        d.add(dish(entrees, "La planche", "Fromages, crudités et tartinables, à partager à 2 ou 3.", 38, "planche-aperitive", 10, false, ing,
                "Mozzarella", 0.1, "Parmesan", 0.05, "Tomates", 0.1, "Huile d'olive", 0.02));
        d.add(dish(entrees, "Bowl veggie", "Riz, avocat, légumes croquants, pois chiches et sauce sésame.", 24, "bowl-vegetarien", 12, false, ing,
                "Riz basmati", 0.1, "Salade", 0.1, "Tomates", 0.08, "Huile d'olive", 0.02));

        d.add(dish(plats, "Entrecôte", "300 g de bœuf grillé, sauce au poivre maison, pommes grenaille.", 58, "entrecote", 25, true, ing,
                "Bœuf", 0.3, "Pommes de terre", 0.25, "Crème fraîche", 0.05));
        d.add(dish(plats, "Steak frites", "Steak de bœuf grillé, frites fraîches coupées au couteau, salade verte.", 45, "steak-frites", 20, false, ing,
                "Bœuf", 0.22, "Pommes de terre", 0.3, "Huile d'olive", 0.03));
        d.add(dish(plats, "Saumon grillé", "Pavé de saumon grillé, légumes de saison, beurre citronné.", 52, "saumon-grille", 22, true, ing,
                "Saumon", 0.22, "Citrons", 0.05, "Huile d'olive", 0.02, "Salade", 0.05));
        d.add(dish(plats, "Poulet grillé", "Suprême de poulet mariné aux herbes, grillé, servi avec des pommes de terre rôties.", 34, "poulet-grille", 25, false, ing,
                "Poulet", 0.3, "Pommes de terre", 0.2, "Huile d'olive", 0.02));
        d.add(dish(plats, "Curry poulet", "Poulet mijoté dans une sauce curry crémeuse, riz basmati parfumé.", 32, "curry-poulet", 25, false, ing,
                "Poulet", 0.2, "Riz basmati", 0.15, "Épices curry", 0.01, "Crème fraîche", 0.05));
        d.add(dish(plats, "Wok de la mer", "Riz sauté au wok, crevettes, calamars, légumes et citron.", 42, "riz-fruits-de-mer", 25, false, ing,
                "Riz basmati", 0.15, "Crevettes", 0.12, "Citrons", 0.03, "Huile d'olive", 0.02));
        d.add(dish(plats, "Crevettes à l'ail", "Crevettes royales sautées à l'ail et au persil, riz pilaf.", 48, "crevettes", 18, false, ing,
                "Crevettes", 0.2, "Riz basmati", 0.1, "Huile d'olive", 0.02, "Citrons", 0.03));

        d.add(dish(pizzas, "Margherita", "La pizza simple : tomate, mozzarella fior di latte, basilic frais.", 24, "pizza-margherita", 15, true, ing,
                "Farine", 0.2, "Tomates", 0.1, "Mozzarella", 0.15, "Basilic frais", 0.005, "Huile d'olive", 0.01));
        d.add(dish(pizzas, "Pizza veggie", "Sauce tomate, mozzarella, poivrons, champignons, oignons rouges et olives.", 27, "pizza-vegetarienne", 15, false, ing,
                "Farine", 0.2, "Tomates", 0.12, "Mozzarella", 0.12, "Huile d'olive", 0.01));
        d.add(dish(pizzas, "Arrabbiata", "Penne, sauce tomate pimentée à l'ail, persil frais.", 23, "penne-arrabbiata", 15, false, ing,
                "Pâtes", 0.15, "Tomates", 0.15, "Huile d'olive", 0.02));
        d.add(dish(pizzas, "Alfredo", "Fettuccine fraîches, sauce crème et parmesan, poivre noir.", 29, "fettuccine", 15, false, ing,
                "Pâtes", 0.15, "Crème fraîche", 0.1, "Parmesan", 0.03));
        d.add(dish(pizzas, "Tomate basilic", "Pâtes fraîches, tomates cerises confites, basilic et huile d'olive.", 26, "pates-tomates-cerises", 15, false, ing,
                "Pâtes", 0.15, "Tomates", 0.12, "Basilic frais", 0.005, "Huile d'olive", 0.02));

        d.add(dish(burgers, "Le 7/7", "Le burger de tous les jours : bœuf 180 g, cheddar, oignons caramélisés, sauce maison, frites.", 32, "burger-maison", 15, true, ing,
                "Pain burger", 1, "Bœuf", 0.18, "Salade", 0.03, "Tomates", 0.04, "Pommes de terre", 0.2));
        d.add(dish(burgers, "Le Crispy", "Burger au poulet pané croustillant, salade, sauce piquante, frites maison.", 28, "burger-poulet", 15, false, ing,
                "Pain burger", 1, "Poulet", 0.16, "Farine", 0.03, "Salade", 0.03, "Pommes de terre", 0.2));

        d.add(dish(desserts, "Tiramisu", "Biscuits imbibés de café, crème mascarpone, cacao amer.", 16, "tiramisu", 10, true, ing,
                "Mascarpone", 0.08, "Œufs", 1, "Café en grains", 0.01, "Sucre", 0.03));
        d.add(dish(desserts, "Fraisier", "Génoise légère, crème mousseline et fraises fraîches.", 18, "fraisier", 10, false, ing,
                "Fraises", 0.08, "Farine", 0.04, "Crème fraîche", 0.05, "Sucre", 0.03, "Œufs", 1));
        d.add(dish(desserts, "Verrine fraise", "Crème mascarpone vanillée, coulis et fraises fraîches.", 15, "verrine-fraise", 8, false, ing,
                "Fraises", 0.07, "Mascarpone", 0.05, "Sucre", 0.02));
        Dish donuts = dish(desserts, "Donuts", "Deux donuts moelleux glacés au chocolat et aux pépites colorées.", 12, "donuts", 8, false, ing,
                "Farine", 0.08, "Sucre", 0.03, "Chocolat noir", 0.03, "Œufs", 1, "Lait", 0.05);
        donuts.setAvailable(false); // illustre un plat temporairement indisponible
        d.add(donuts);

        d.add(dish(boissons, "Orange pressée", "Oranges fraîches pressées à la minute.", 9, "jus-orange", 5, false, ing,
                "Oranges", 0.4));
        d.add(dish(boissons, "Thé glacé", "Thé noir infusé maison, citron frais et menthe.", 8, "the-glace", 5, false, ing,
                "Thé noir", 0.005, "Citrons", 0.03, "Sucre", 0.02));
        d.add(dish(boissons, "Sunset", "Cocktail sans alcool : orange, citron vert, grenadine.", 14, "mocktail", 7, false, ing,
                "Oranges", 0.2, "Citrons", 0.05, "Sucre", 0.02));
        d.add(dish(boissons, "Café latte", "Expresso et lait mousseux.", 7.5, "latte", 5, false, ing,
                "Café en grains", 0.018, "Lait", 0.2));
        d.add(dish(boissons, "Milkshake choco", "Lait, glace vanille et chocolat noir, chantilly.", 13, "milkshake", 6, false, ing,
                "Lait", 0.25, "Chocolat noir", 0.04, "Sucre", 0.02));

        return dishRepository.saveAll(d);
    }

    private Category category(String name, String description, String image, int order) {
        return Category.builder().name(name).description(description)
                .imageUrl("/images/dishes/" + image + ".jpg").displayOrder(order).build();
    }

    private Dish dish(Category category, String name, String description, double price, String image, int prepTime,
                      boolean featured, Map<String, Ingredient> ing, Object... recipe) {
        Dish dish = Dish.builder()
                .name(name).description(description).price(bd(price).setScale(2, RoundingMode.HALF_UP))
                .imageUrl("/images/dishes/" + image + ".jpg")
                .preparationTime(prepTime).featured(featured).available(true)
                .category(category)
                .build();
        for (int i = 0; i < recipe.length; i += 2) {
            Ingredient ingredient = Objects.requireNonNull(ing.get((String) recipe[i]), "Ingrédient inconnu : " + recipe[i]);
            dish.addIngredient(ingredient, bd(((Number) recipe[i + 1]).doubleValue()));
        }
        return dish;
    }

    // ------------------------------------------------------------------ Tables & clients

    private List<DiningTable> initTables() {
        Object[][] data = {
                {1, 2, "Salle"}, {2, 2, "Salle"}, {3, 4, "Salle"}, {4, 4, "Salle"}, {5, 4, "Salle"}, {6, 6, "Salle"},
                {7, 2, "Terrasse"}, {8, 4, "Terrasse"}, {9, 4, "Terrasse"}, {10, 6, "Terrasse"},
                {11, 8, "Salon privé"}, {12, 10, "Salon privé"}
        };
        List<DiningTable> tables = new ArrayList<>();
        for (Object[] row : data) {
            tables.add(DiningTable.builder().number((int) row[0]).capacity((int) row[1]).location((String) row[2]).build());
        }
        tables.get(9).setStatus(TableStatus.HORS_SERVICE); // table 10 : terrasse en travaux
        return diningTableRepository.saveAll(tables);
    }

    private List<Customer> initCustomers(User clientUser) {
        String[][] data = {
                {"Yasmine", "Trabelsi", "yasmine.trabelsi@example.com", "+216 22 145 678", "12 rue de Marseille, Tunis"},
                {"Mehdi", "Gharbi", "mehdi.gharbi@example.com", "+216 98 234 511", "45 avenue Habib Bourguiba, La Marsa"},
                {"Sarra", "Ben Ali", "sarra.benali@example.com", "+216 25 876 302", "8 rue Ibn Khaldoun, Ariana"},
                {"Karim", "Jaziri", "karim.jaziri@example.com", "+216 54 302 119", "23 rue de Carthage, Le Kram"},
                {"Ines", "Bouzid", "ines.bouzid@example.com", "+216 29 611 450", "5 impasse des Jasmins, Sidi Bou Saïd"},
                {"Omar", "Hammami", "omar.hammami@example.com", "+216 97 450 233", "71 avenue de la Liberté, Tunis"},
                {"Nour", "Chaabane", "nour.chaabane@example.com", "+216 50 118 764", "3 rue du Lac Léman, Les Berges du Lac"},
                {"Anis", "Mejri", "anis.mejri@example.com", "+216 21 907 345", "19 rue Alain Savary, El Menzah"},
                {"Leila", "Ferchichi", "leila.ferchichi@example.com", "+216 93 655 820", "60 avenue Mohamed V, Tunis"},
                {"Walid", "Saidi", "walid.saidi@example.com", "+216 26 340 991", "14 rue de Rome, La Goulette"}
        };
        List<Customer> customers = new ArrayList<>();
        for (String[] row : data) {
            customers.add(Customer.builder().firstName(row[0]).lastName(row[1]).email(row[2]).phone(row[3]).address(row[4]).build());
        }
        customers.get(0).setUser(clientUser);
        return customerRepository.saveAll(customers);
    }

    private List<DeliveryPerson> initDeliveryPersons(User livreurUser) {
        List<DeliveryPerson> list = List.of(
                DeliveryPerson.builder().firstName("Sami").lastName("Ayari").phone("+216 55 210 300")
                        .email("sami.ayari@koulwakel.tn").user(livreurUser).available(false).build(),
                DeliveryPerson.builder().firstName("Hela").lastName("Mansour").phone("+216 52 448 120")
                        .email("hela.mansour@koulwakel.tn").available(true).build(),
                DeliveryPerson.builder().firstName("Fares").lastName("Khelifi").phone("+216 58 903 774")
                        .email("fares.khelifi@koulwakel.tn").available(false).build(),
                DeliveryPerson.builder().firstName("Rim").lastName("Dridi").phone("+216 24 761 008")
                        .email("rim.dridi@koulwakel.tn").available(false).status(DeliveryPersonStatus.EN_CONGE).build()
        );
        return deliveryPersonRepository.saveAll(list);
    }

    // ------------------------------------------------------------------ Réservations

    private void initReservations(List<Customer> customers, List<DiningTable> tables) {
        List<DiningTable> usable = tables.stream().filter(t -> t.getStatus() != TableStatus.HORS_SERVICE).toList();
        LocalTime[] slots = {LocalTime.of(12, 30), LocalTime.of(19, 30), LocalTime.of(20, 30)};
        String[] comments = {null, "Anniversaire, merci de prévoir une bougie.", null, "Table au calme si possible.",
                "Chaise haute pour un enfant.", null, "Allergie aux fruits à coque."};
        List<Reservation> reservations = new ArrayList<>();
        LocalDate today = LocalDate.now();

        for (int offset = -14; offset <= 10; offset++) {
            if (offset % 2 != 0 && offset != 1) continue; // un jour sur deux, plus demain
            LocalDate date = today.plusDays(offset);
            int count = offset == 0 ? 3 : 1 + random.nextInt(2);
            for (int k = 0; k < count; k++) {
                Customer customer = customers.get(random.nextInt(customers.size()));
                DiningTable table = usable.get((k * 3 + Math.abs(offset)) % usable.size()); // tables distinctes le même jour
                int partySize = Math.max(1, Math.min(table.getCapacity(), 2 + random.nextInt(3)));
                ReservationStatus status;
                if (offset < 0) status = random.nextInt(8) == 0 ? ReservationStatus.ANNULEE : ReservationStatus.TERMINEE;
                else if (offset == 0) status = ReservationStatus.CONFIRMEE;
                else status = random.nextBoolean() ? ReservationStatus.CONFIRMEE : ReservationStatus.EN_ATTENTE;

                reservations.add(Reservation.builder()
                        .reference("RES-" + date.format(REF_DATE) + "-" + (k + 1))
                        .customer(customer).table(table)
                        .reservationDate(date).reservationTime(slots[k % slots.length])
                        .partySize(partySize)
                        .comment(comments[random.nextInt(comments.length)])
                        .status(status)
                        .build());
            }
        }
        reservationRepository.saveAll(reservations);
    }

    // ------------------------------------------------------------------ Commandes & livraisons

    private List<Order> initOrders(List<Dish> dishes, List<Customer> customers, List<DiningTable> tables,
                                   List<DeliveryPerson> deliveryPersons) {
        List<Dish> available = dishes.stream().filter(Dish::isAvailable).toList();
        List<DiningTable> usableTables = tables.stream().filter(t -> t.getStatus() != TableStatus.HORS_SERVICE).toList();
        List<DeliveryPerson> historicCouriers = deliveryPersons.subList(0, 4);
        List<Order> orders = new ArrayList<>();
        LocalDate today = LocalDate.now();

        // 59 derniers jours : commandes terminées (ou annulées)
        for (int daysAgo = 59; daysAgo >= 1; daysAgo--) {
            LocalDate date = today.minusDays(daysAgo);
            boolean weekend = date.getDayOfWeek().getValue() >= 5;
            int count = (weekend ? 4 : 2) + random.nextInt(3);
            for (int n = 1; n <= count; n++) {
                LocalDateTime at = date.atTime(random.nextBoolean() ? 12 : 19, 0).plusMinutes(random.nextInt(150));
                OrderType type = randomType();
                boolean cancelled = random.nextInt(12) == 0;
                Order order = buildOrder(date, n, at, type, cancelled ? OrderStatus.ANNULEE : OrderStatus.LIVREE,
                        available, customers, usableTables);
                if (type == OrderType.LIVRAISON) {
                    Delivery delivery = order.getDelivery();
                    if (cancelled) {
                        delivery.setStatus(DeliveryStatus.ECHOUEE);
                    } else {
                        delivery.setDeliveryPerson(historicCouriers.get(random.nextInt(historicCouriers.size())));
                        delivery.setStatus(DeliveryStatus.LIVREE);
                        delivery.setAssignedAt(at.plusMinutes(15));
                        delivery.setDeliveredAt(at.plusMinutes(35 + random.nextInt(25)));
                    }
                }
                orders.add(order);
            }
        }

        // Aujourd'hui : commandes à tous les stades du cycle de vie
        LocalDateTime now = LocalDateTime.now();
        Object[][] todays = {
                {OrderType.SUR_PLACE, OrderStatus.LIVREE, 200},
                {OrderType.A_EMPORTER, OrderStatus.LIVREE, 170},
                {OrderType.LIVRAISON, OrderStatus.LIVREE, 150},
                {OrderType.LIVRAISON, OrderStatus.EN_LIVRAISON, 55},
                {OrderType.LIVRAISON, OrderStatus.PRETE, 35},
                {OrderType.SUR_PLACE, OrderStatus.EN_PREPARATION, 25},
                {OrderType.A_EMPORTER, OrderStatus.CONFIRMEE, 15},
                {OrderType.LIVRAISON, OrderStatus.EN_ATTENTE, 8},
                {OrderType.SUR_PLACE, OrderStatus.EN_ATTENTE, 3}
        };
        DeliveryPerson sami = deliveryPersons.get(0);
        DeliveryPerson fares = deliveryPersons.get(2);
        int n = 1;
        for (Object[] row : todays) {
            OrderType type = (OrderType) row[0];
            OrderStatus status = (OrderStatus) row[1];
            LocalDateTime at = now.minusMinutes((int) row[2]);
            Order order = buildOrder(today, n++, at, type, status, available, customers, usableTables);
            if (type == OrderType.SUR_PLACE && status != OrderStatus.LIVREE && order.getTable() != null) {
                order.getTable().setStatus(TableStatus.OCCUPEE);
            }
            if (type == OrderType.LIVRAISON) {
                Delivery delivery = order.getDelivery();
                switch (status) {
                    case LIVREE -> {
                        delivery.setDeliveryPerson(sami);
                        delivery.setStatus(DeliveryStatus.LIVREE);
                        delivery.setAssignedAt(at.plusMinutes(15));
                        delivery.setDeliveredAt(at.plusMinutes(45));
                    }
                    case EN_LIVRAISON -> {
                        delivery.setDeliveryPerson(fares);
                        delivery.setStatus(DeliveryStatus.EN_COURS);
                        delivery.setAssignedAt(at.plusMinutes(20));
                    }
                    case PRETE -> {
                        delivery.setDeliveryPerson(sami);
                        delivery.setStatus(DeliveryStatus.ASSIGNEE);
                        delivery.setAssignedAt(at.plusMinutes(20));
                    }
                    default -> delivery.setStatus(DeliveryStatus.EN_ATTENTE);
                }
            }
            orders.add(order);
        }
        return orderRepository.saveAll(orders);
    }

    private OrderType randomType() {
        int r = random.nextInt(100);
        if (r < 45) return OrderType.SUR_PLACE;
        if (r < 70) return OrderType.A_EMPORTER;
        return OrderType.LIVRAISON;
    }

    private Order buildOrder(LocalDate date, int seq, LocalDateTime at, OrderType type, OrderStatus status,
                             List<Dish> dishes, List<Customer> customers, List<DiningTable> tables) {
        Customer customer = customers.get(random.nextInt(customers.size()));
        Order order = Order.builder()
                .orderNumber(String.format("CMD-%s-%03d", date.format(REF_DATE), seq))
                .orderDate(at)
                .type(type)
                .status(status)
                .customer(customer)
                .paymentMethod(type == OrderType.LIVRAISON ? PaymentMethod.A_LA_LIVRAISON : PaymentMethod.SUR_PLACE)
                .paid(status == OrderStatus.LIVREE)
                // stock déduit dès la confirmation ; une commande en attente ou annulée n'a rien consommé
                .stockDeducted(status != OrderStatus.EN_ATTENTE && status != OrderStatus.ANNULEE)
                .notes(random.nextInt(5) == 0 ? "Sans oignons, merci." : null)
                .build();

        List<Dish> pool = new ArrayList<>(dishes);
        Collections.shuffle(pool, random);
        int lines = 1 + random.nextInt(4);
        for (int i = 0; i < lines; i++) {
            order.addItem(pool.get(i), 1 + random.nextInt(i == 0 ? 3 : 2));
        }

        if (type == OrderType.SUR_PLACE) {
            order.setTable(tables.get(random.nextInt(tables.size())));
        } else if (type == OrderType.LIVRAISON) {
            order.setDelivery(Delivery.builder()
                    .address(customer.getAddress())
                    .contactPhone(customer.getPhone())
                    .instructions(random.nextInt(3) == 0 ? "Sonner à l'interphone, 2e étage." : null)
                    .deliveryFee(DELIVERY_FEE)
                    .build());
        }
        order.setTotalAmount(order.computeTotal());
        return order;
    }

    private static BigDecimal bd(double value) {
        return BigDecimal.valueOf(value);
    }
}
