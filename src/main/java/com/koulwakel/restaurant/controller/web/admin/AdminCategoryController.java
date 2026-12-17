package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.CategoryForm;
import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.service.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Catégories de la carte. Consultation pour tout le personnel ; création, modification et suppression pour
 * l'administrateur. Une catégorie qui contient des plats ne se supprime qu'en déplaçant ses plats.
 */
@Controller
@RequestMapping("/admin/carte/categories")
@RequiredArgsConstructor
public class AdminCategoryController {

    private static final String LIST = "/admin/carte/categories";

    private final CategoryService categoryService;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("categories", categoryService.findAll());
        return "admin/menu/categories";
    }

    @GetMapping("/nouvelle")
    @PreAuthorize("hasRole('ADMIN')")
    public String newCategory(Model model) {
        CategoryForm form = new CategoryForm();
        form.setDisplayOrder(categoryService.findAll().size() + 1);
        model.addAttribute("form", form);
        model.addAttribute("category", null);
        return "admin/menu/category-form";
    }

    @PostMapping("/nouvelle")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("form") CategoryForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        if (AdminSupport.save(result, () -> categoryService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Catégorie « " + form.getName().trim() + " » ajoutée.");
            return "redirect:" + LIST;
        }
        model.addAttribute("category", null);
        return "admin/menu/category-form";
    }

    @GetMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String edit(@PathVariable Long id, Model model) {
        CategoryResponse category = categoryService.findById(id);
        model.addAttribute("form", CategoryForm.from(category));
        model.addAttribute("category", category);
        model.addAttribute("others", categoryService.findAll().stream().filter(c -> !c.id().equals(id)).toList());
        return "admin/menu/category-form";
    }

    @PostMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") CategoryForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        CategoryResponse category = categoryService.findById(id);
        if (AdminSupport.save(result, () -> categoryService.update(id, form.toRequest()))) {
            redirect.addFlashAttribute("success", "Catégorie « " + form.getName().trim() + " » modifiée.");
            return "redirect:" + LIST;
        }
        model.addAttribute("category", category);
        model.addAttribute("others", categoryService.findAll().stream().filter(c -> !c.id().equals(id)).toList());
        return "admin/menu/category-form";
    }

    /** {@code reassignTo} : catégorie qui reçoit les plats de la catégorie supprimée (obligatoire si elle en contient). */
    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, @RequestParam(required = false) Long reassignTo,
                         RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            CategoryResponse category = categoryService.findById(id);
            if (category.dishCount() > 0 && reassignTo == null) {
                throw new BusinessException("La catégorie « " + category.name()
                        + " » contient " + AdminSupport.plural(category.dishCount(), "plat", "plats")
                        + " : choisissez la catégorie qui les recevra.");
            }
            categoryService.delete(id, category.dishCount() > 0 ? reassignTo : null);
            return "Catégorie « " + category.name() + " » supprimée"
                    + (category.dishCount() > 0 ? ", ses plats ont été déplacés." : ".");
        });
        return "redirect:" + (deleted ? LIST : LIST + "/" + id + "/modifier");
    }
}
