package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.menu.DishRequest;
import com.koulwakel.restaurant.dto.menu.DishResponse;
import com.koulwakel.restaurant.dto.menu.RecipeLineRequest;
import com.koulwakel.restaurant.dto.menu.RecipeLineResponse;
import com.koulwakel.restaurant.entity.Dish;
import com.koulwakel.restaurant.entity.DishIngredient;
import com.koulwakel.restaurant.entity.Ingredient;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DishIngredientRepository;
import com.koulwakel.restaurant.repository.DishRepository;
import com.koulwakel.restaurant.repository.IngredientRepository;
import com.koulwakel.restaurant.repository.OrderItemRepository;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

@Service
@RequiredArgsConstructor
@Transactional
public class DishService {

    private final DishRepository dishRepository;
    private final DishIngredientRepository dishIngredientRepository;
    private final IngredientRepository ingredientRepository;
    private final OrderItemRepository orderItemRepository;
    private final CategoryService categoryService;
    private final FileStorageService fileStorageService;

    /**
     * Recherche dynamique multicritère (Specification JPA) : chaque critère est facultatif.
     *
     * @param query texte cherché dans le nom ou la description
     */
    @Transactional(readOnly = true)
    public PageResponse<DishResponse> search(String query, Long categoryId, Boolean available,
                                             BigDecimal minPrice, BigDecimal maxPrice, Pageable pageable) {
        Specification<Dish> spec = (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("name")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern)));
            }
            if (categoryId != null) {
                predicates.add(cb.equal(root.get("category").get("id"), categoryId));
            }
            if (available != null) {
                predicates.add(cb.equal(root.get("available"), available));
            }
            if (minPrice != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageResponse.of(dishRepository.findAll(spec, pageable).map(DishResponse::from));
    }

    /**
     * Plats d'une catégorie dans une fourchette de prix.
     * {@code onlyAvailable} : version JPQL (carte publique) ; sinon requête dérivée (tous les plats).
     */
    @Transactional(readOnly = true)
    public List<DishResponse> findByCategoryAndPriceRange(Long categoryId, BigDecimal minPrice, BigDecimal maxPrice,
                                                          boolean onlyAvailable) {
        categoryService.getEntity(categoryId);
        BigDecimal min = minPrice != null ? minPrice : BigDecimal.ZERO;
        BigDecimal max = maxPrice != null ? maxPrice : new BigDecimal("99999999.99");
        if (min.compareTo(max) > 0) {
            throw new InvalidRequestException("Le prix minimum doit être inférieur ou égal au prix maximum.");
        }
        List<Dish> dishes = onlyAvailable
                ? dishRepository.findAvailableByCategoryAndPriceRange(categoryId, min, max)
                : dishRepository.findByCategoryIdAndPriceBetweenOrderByPriceAsc(categoryId, min, max);
        return dishes.stream().map(DishResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public List<DishResponse> findFeatured() {
        return dishRepository.findByFeaturedTrueAndAvailableTrueOrderByNameAsc().stream().map(DishResponse::from).toList();
    }

    /** Suggestions de la fiche plat : jusqu'à 4 autres plats disponibles de la même catégorie. */
    @Transactional(readOnly = true)
    public List<DishResponse> findRelated(Long categoryId, Long excludedDishId) {
        return dishRepository.findTop4ByCategoryIdAndAvailableTrueAndIdNotOrderByFeaturedDescNameAsc(categoryId, excludedDishId)
                .stream().map(DishResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DishResponse findById(Long id) {
        return DishResponse.from(getEntity(id));
    }

    public DishResponse create(DishRequest request) {
        String name = request.name().trim();
        if (dishRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Un plat nommé « " + name + " » existe déjà.");
        }
        Dish dish = new Dish();
        apply(dish, request);
        return DishResponse.from(dishRepository.save(dish));
    }

    public DishResponse update(Long id, DishRequest request) {
        Dish dish = getEntity(id);
        String name = request.name().trim();
        if (dishRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException("Un plat nommé « " + name + " » existe déjà.");
        }
        apply(dish, request);
        return DishResponse.from(dish);
    }

    public DishResponse updateAvailability(Long id, boolean available) {
        Dish dish = getEntity(id);
        dish.setAvailable(available);
        return DishResponse.from(dish);
    }

    /**
     * Un plat déjà commandé ne peut pas être supprimé (l'historique des ventes en dépend) :
     * il faut le rendre indisponible.
     */
    public void delete(Long id) {
        Dish dish = getEntity(id);
        long orderLines = orderItemRepository.countByDishId(id);
        if (orderLines > 0) {
            throw new BusinessException("Le plat « " + dish.getName() + " » a déjà été commandé (" + orderLines
                    + (orderLines > 1 ? " lignes" : " ligne") + " de commande) : rendez-le indisponible plutôt que de le supprimer.");
        }
        String image = dish.getImageUrl();
        dishRepository.delete(dish);
        fileStorageService.deleteIfUploaded(image);
    }

    public DishResponse uploadImage(Long id, MultipartFile file) {
        Dish dish = getEntity(id);
        String previous = dish.getImageUrl();
        dish.setImageUrl(fileStorageService.storeImage(file, "dishes"));
        fileStorageService.deleteIfUploaded(previous);
        return DishResponse.from(dish);
    }

    // ----------------------------------------------------------------- Recette

    @Transactional(readOnly = true)
    public List<RecipeLineResponse> getRecipe(Long dishId) {
        getEntity(dishId);
        return dishIngredientRepository.findRecipe(dishId).stream().map(RecipeLineResponse::from).toList();
    }

    /** Remplace entièrement la recette du plat (un ingrédient ne peut apparaître qu'une fois). */
    public List<RecipeLineResponse> replaceRecipe(Long dishId, List<RecipeLineRequest> lines) {
        Dish dish = getEntity(dishId);
        Set<Long> seen = new HashSet<>();
        for (RecipeLineRequest line : lines) {
            if (!seen.add(line.ingredientId())) {
                throw new BusinessException("L'ingrédient " + line.ingredientId() + " apparaît plusieurs fois dans la recette.");
            }
        }
        Map<Long, DishIngredient> existing = new HashMap<>();
        dish.getIngredients().forEach(di -> existing.put(di.getIngredient().getId(), di));

        // Mise à jour en place des lignes conservées, suppression des autres (orphanRemoval), ajout des nouvelles
        dish.getIngredients().removeIf(di -> !seen.contains(di.getIngredient().getId()));
        for (RecipeLineRequest line : lines) {
            DishIngredient current = existing.get(line.ingredientId());
            if (current != null) {
                current.setQuantityRequired(line.quantity());
            } else {
                Ingredient ingredient = ingredientRepository.findById(line.ingredientId())
                        .orElseThrow(() -> new ResourceNotFoundException("Ingrédient", line.ingredientId()));
                dish.addIngredient(ingredient, line.quantity());
            }
        }
        dishRepository.flush();
        return dishIngredientRepository.findRecipe(dishId).stream().map(RecipeLineResponse::from).toList();
    }

    Dish getEntity(Long id) {
        return dishRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Plat", id));
    }

    private void apply(Dish dish, DishRequest request) {
        dish.setName(request.name().trim());
        dish.setDescription(blankToNull(request.description()));
        dish.setPrice(request.price());
        String imageUrl = blankToNull(request.imageUrl());
        if (imageUrl != null || dish.getImageUrl() == null) {
            dish.setImageUrl(imageUrl);
        }
        dish.setAvailable(request.available());
        dish.setFeatured(Boolean.TRUE.equals(request.featured()));
        dish.setPreparationTime(request.preparationTime());
        dish.setCategory(categoryService.getEntity(request.categoryId()));
    }
}
