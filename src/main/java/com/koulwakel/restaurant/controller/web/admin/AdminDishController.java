package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.DishForm;
import com.koulwakel.restaurant.dto.admin.RecipeForm;
import com.koulwakel.restaurant.dto.menu.DishResponse;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.service.CategoryService;
import com.koulwakel.restaurant.service.DishService;
import com.koulwakel.restaurant.service.IngredientService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Plats de la carte : recherche, filtres et pagination ; disponibilité (personnel) ; fiche, photo, prix et
 * recette (administrateur). Un plat déjà vendu ne se supprime pas : on le rend indisponible.
 */
@Controller
@RequestMapping("/admin/carte/plats")
@RequiredArgsConstructor
public class AdminDishController {

    private static final String LIST = "/admin/carte/plats";

    private final DishService dishService;
    private final CategoryService categoryService;
    private final IngredientService ingredientService;

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Long categorie,
                       @RequestParam(required = false) Boolean dispo,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", dishService.search(q, categorie, dispo, null, null,
                PageRequest.of(Math.max(page, 0), AdminSupport.PAGE_SIZE,
                        Sort.by("category.displayOrder", "category.name", "name"))));
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("q", q);
        model.addAttribute("categorie", categorie);
        model.addAttribute("dispo", dispo);
        return "admin/menu/dishes";
    }

    /** Le personnel retire un plat de la carte le temps d'une rupture, puis le remet. */
    @PostMapping("/{id}/disponibilite")
    public String availability(@PathVariable Long id, @RequestParam boolean available,
                               @RequestParam(required = false) String back, RedirectAttributes redirect) {
        AdminSupport.attempt(redirect, () -> {
            DishResponse dish = dishService.updateAvailability(id, available);
            return "« " + dish.name() + " » est " + (dish.available() ? "de nouveau disponible." : "indisponible.");
        });
        return AdminSupport.back(back, LIST);
    }

    @GetMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String newDish(@RequestParam(required = false) Long categorie, Model model) {
        DishForm form = new DishForm();
        form.setCategoryId(categorie);
        model.addAttribute("form", form);
        return form(model, null);
    }

    @PostMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("form") DishForm form, BindingResult result,
                         @RequestParam(required = false) MultipartFile photo, Model model, RedirectAttributes redirect) {
        DishResponse[] saved = new DishResponse[1];
        if (!AdminSupport.save(result, () -> saved[0] = dishService.create(form.toRequest()))) {
            return form(model, null);
        }
        String photoError = storePhoto(saved[0].id(), photo);
        if (photoError != null) {
            redirect.addFlashAttribute("error", "Plat « " + saved[0].name() + " » ajouté, mais la photo n'a pas été "
                    + "enregistrée : " + photoError);
            return "redirect:" + LIST + "/" + saved[0].id() + "/modifier";
        }
        redirect.addFlashAttribute("success", "Plat « " + saved[0].name() + " » ajouté à la carte.");
        return "redirect:" + LIST + "/" + saved[0].id() + "/modifier";
    }

    @GetMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String edit(@PathVariable Long id, Model model) {
        DishResponse dish = dishService.findById(id);
        model.addAttribute("form", DishForm.from(dish));
        return form(model, dish);
    }

    @PostMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") DishForm form, BindingResult result,
                         @RequestParam(required = false) MultipartFile photo, Model model, RedirectAttributes redirect) {
        DishResponse dish = dishService.findById(id);
        if (!AdminSupport.save(result, () -> dishService.update(id, form.toRequest()))) {
            return form(model, dish);
        }
        String photoError = storePhoto(id, photo);
        if (photoError != null) {
            redirect.addFlashAttribute("error", "Modifications enregistrées, mais la photo n'a pas été changée : " + photoError);
        } else {
            redirect.addFlashAttribute("success", "Plat « " + form.getName().trim() + " » enregistré.");
        }
        return "redirect:" + LIST + "/" + id + "/modifier";
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            String name = dishService.findById(id).name();
            dishService.delete(id);
            return "Plat « " + name + " » supprimé de la carte.";
        });
        return "redirect:" + (deleted ? LIST : LIST + "/" + id + "/modifier");
    }

    // ----------------------------------------------------------------- Recette

    @GetMapping("/{id}/recette")
    public String recipe(@PathVariable Long id, Model model) {
        DishResponse dish = dishService.findById(id);
        model.addAttribute("form", RecipeForm.from(dishService.getRecipe(id)));
        return recipePage(model, dish);
    }

    @PostMapping("/{id}/recette")
    @PreAuthorize("hasRole('ADMIN')")
    public String saveRecipe(@PathVariable Long id, @Valid @ModelAttribute("form") RecipeForm form, BindingResult result,
                             Model model, RedirectAttributes redirect) {
        DishResponse dish = dishService.findById(id);
        form.validate(result);
        if (AdminSupport.save(result, () -> dishService.replaceRecipe(id, form.toRequest()))) {
            int count = form.toRequest().size();
            redirect.addFlashAttribute("success", "Recette de « " + dish.name() + " » enregistrée ("
                    + AdminSupport.plural(count, "ingrédient", "ingrédients") + ").");
            return "redirect:" + LIST + "/" + id + "/recette";
        }
        form.withEmptyLines();
        return recipePage(model, dish);
    }

    private String recipePage(Model model, DishResponse dish) {
        model.addAttribute("dish", dish);
        model.addAttribute("recipe", dishService.getRecipe(dish.id()));
        model.addAttribute("ingredients", ingredientService.search(null,
                PageRequest.of(0, 1000, Sort.by("name"))).content());
        return "admin/menu/recipe";
    }

    private String form(Model model, DishResponse dish) {
        model.addAttribute("dish", dish);
        model.addAttribute("categories", categoryService.findAll());
        return "admin/menu/dish-form";
    }

    /** Enregistre la photo envoyée avec le formulaire ; renvoie le message d'erreur éventuel. */
    private String storePhoto(Long dishId, MultipartFile photo) {
        if (photo == null || photo.isEmpty()) {
            return null;
        }
        try {
            dishService.uploadImage(dishId, photo);
            return null;
        } catch (BusinessException e) {
            return e.getMessage();
        }
    }
}
