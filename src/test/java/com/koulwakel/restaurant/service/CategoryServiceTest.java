package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.menu.CategoryRequest;
import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import com.koulwakel.restaurant.entity.Category;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.CategoryRepository;
import com.koulwakel.restaurant.repository.DishRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static com.koulwakel.restaurant.service.Fixtures.category;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.AdditionalAnswers.returnsFirstArg;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CategoryService : CRUD et suppression protégée")
class CategoryServiceTest {

    @Mock private CategoryRepository categoryRepository;
    @Mock private DishRepository dishRepository;
    @InjectMocks private CategoryService service;

    @Test
    @DisplayName("création : nom nettoyé, champs vides ramenés à null, ordre 0 par défaut")
    void createNormalisesInput() {
        when(categoryRepository.existsByNameIgnoreCase("Desserts")).thenReturn(false);
        when(categoryRepository.save(any(Category.class))).then(returnsFirstArg());

        CategoryResponse response = service.create(new CategoryRequest("  Desserts ", " ", null, null));

        assertThat(response.name()).isEqualTo("Desserts");
        assertThat(response.description()).isNull();
        assertThat(response.displayOrder()).isZero();
        assertThat(response.dishCount()).isZero();
    }

    @Test
    @DisplayName("création : un nom déjà pris (sans tenir compte de la casse) donne un conflit")
    void duplicateNameIsRefused() {
        when(categoryRepository.existsByNameIgnoreCase("desserts")).thenReturn(true);

        assertThatThrownBy(() -> service.create(new CategoryRequest("desserts", null, null, 2)))
                .isInstanceOf(DuplicateResourceException.class).hasMessageContaining("existe déjà");
        verify(categoryRepository, never()).save(any());
    }

    @Test
    @DisplayName("modification : le nom d'une autre catégorie est refusé")
    void renameToAnotherCategoryNameIsRefused() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1, "Entrées")));
        when(categoryRepository.existsByNameIgnoreCaseAndIdNot("Desserts", 1L)).thenReturn(true);

        assertThatThrownBy(() -> service.update(1L, new CategoryRequest("Desserts", null, null, 1)))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    @DisplayName("suppression d'une catégorie qui contient des plats : refusée sans catégorie de remplacement")
    void deleteWithDishesNeedsATarget() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1, "Entrées")));
        when(dishRepository.countByCategoryId(1L)).thenReturn(3L);

        assertThatThrownBy(() -> service.delete(1L, null))
                .isInstanceOf(BusinessException.class)
                .hasMessage("La catégorie « Entrées » contient 3 plats : choisissez la catégorie qui les recevra avant de la supprimer.");
        verify(categoryRepository, never()).deleteById(anyLong());
    }

    @Test
    @DisplayName("message au singulier pour un seul plat")
    void singularMessage() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1, "Entrées")));
        when(dishRepository.countByCategoryId(1L)).thenReturn(1L);

        assertThatThrownBy(() -> service.delete(1L, null)).hasMessageContaining("contient 1 plat :");
    }

    @Test
    @DisplayName("la catégorie de remplacement doit être différente")
    void targetMustDiffer() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1, "Entrées")));
        when(dishRepository.countByCategoryId(1L)).thenReturn(2L);

        assertThatThrownBy(() -> service.delete(1L, 1L)).isInstanceOf(BusinessException.class);
    }

    @Test
    @DisplayName("avec une catégorie de remplacement, les plats sont déplacés puis la catégorie supprimée")
    void deleteMovesDishesFirst() {
        Category target = category(2, "Plats principaux");
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1, "Entrées")));
        when(categoryRepository.findById(2L)).thenReturn(Optional.of(target));
        when(dishRepository.countByCategoryId(1L)).thenReturn(2L);

        service.delete(1L, 2L);

        var inOrder = inOrder(dishRepository, categoryRepository);
        inOrder.verify(dishRepository).moveDishesToCategory(1L, target);
        inOrder.verify(categoryRepository).deleteById(1L);
    }

    @Test
    @DisplayName("une catégorie vide est supprimée directement")
    void emptyCategoryIsDeleted() {
        when(categoryRepository.findById(1L)).thenReturn(Optional.of(category(1, "Entrées")));
        when(dishRepository.countByCategoryId(1L)).thenReturn(0L);

        service.delete(1L, null);

        verify(categoryRepository).deleteById(1L);
        verify(dishRepository, never()).moveDishesToCategory(anyLong(), any());
    }

    @Test
    @DisplayName("catégorie inconnue : introuvable")
    void unknownCategory() {
        when(categoryRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(9L)).isInstanceOf(ResourceNotFoundException.class);
    }
}
