package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.menu.CategoryRequest;
import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import com.koulwakel.restaurant.entity.Category;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.CategoryRepository;
import com.koulwakel.restaurant.repository.DishRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final DishRepository dishRepository;

    @Transactional(readOnly = true)
    public List<CategoryResponse> findAll() {
        return categoryRepository.findAllWithDishCount();
    }

    @Transactional(readOnly = true)
    public CategoryResponse findById(Long id) {
        Category category = getEntity(id);
        return CategoryResponse.from(category, dishRepository.countByCategoryId(id));
    }

    public CategoryResponse create(CategoryRequest request) {
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCase(name)) {
            throw new DuplicateResourceException("Une catégorie nommée « " + name + " » existe déjà.");
        }
        Category category = new Category();
        apply(category, request);
        return CategoryResponse.from(categoryRepository.save(category), 0);
    }

    public CategoryResponse update(Long id, CategoryRequest request) {
        Category category = getEntity(id);
        String name = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new DuplicateResourceException("Une catégorie nommée « " + name + " » existe déjà.");
        }
        apply(category, request);
        return CategoryResponse.from(category, dishRepository.countByCategoryId(id));
    }

    /**
     * Supprime une catégorie. Si elle contient encore des plats, la suppression est refusée,
     * sauf si une catégorie de remplacement est fournie : les plats y sont alors déplacés.
     */
    public void delete(Long id, Long reassignToCategoryId) {
        Category category = getEntity(id);
        long dishCount = dishRepository.countByCategoryId(id);
        if (dishCount > 0) {
            if (reassignToCategoryId == null) {
                throw new BusinessException("La catégorie « " + category.getName() + " » contient " + dishCount
                        + (dishCount > 1 ? " plats" : " plat") + " : choisissez la catégorie qui les recevra avant de la supprimer.");
            }
            if (reassignToCategoryId.equals(id)) {
                throw new BusinessException("La catégorie de remplacement doit être différente de celle supprimée.");
            }
            Category target = getEntity(reassignToCategoryId);
            dishRepository.moveDishesToCategory(id, target);
        }
        categoryRepository.deleteById(id);
    }

    Category getEntity(Long id) {
        return categoryRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Catégorie", id));
    }

    private void apply(Category category, CategoryRequest request) {
        category.setName(request.name().trim());
        category.setDescription(blankToNull(request.description()));
        category.setImageUrl(blankToNull(request.imageUrl()));
        category.setDisplayOrder(request.displayOrder() != null ? request.displayOrder() : 0);
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
