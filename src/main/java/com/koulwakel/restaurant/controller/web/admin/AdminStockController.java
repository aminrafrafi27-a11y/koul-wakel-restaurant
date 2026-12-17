package com.koulwakel.restaurant.controller.web.admin;

import com.koulwakel.restaurant.dto.admin.IngredientForm;
import com.koulwakel.restaurant.dto.admin.MovementForm;
import com.koulwakel.restaurant.dto.stock.IngredientResponse;
import com.koulwakel.restaurant.dto.stock.StockMovementResponse;
import com.koulwakel.restaurant.entity.enums.MovementType;
import com.koulwakel.restaurant.service.IngredientService;
import com.koulwakel.restaurant.service.StockService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

/**
 * Stock : ingrédients avec alerte de seuil, entrées et sorties saisies par le personnel, historique des mouvements
 * (y compris les sorties automatiques à la confirmation des commandes). Fiches ingrédients : administrateur.
 */
@Controller
@RequestMapping("/admin/stock")
@RequiredArgsConstructor
public class AdminStockController {

    private static final String LIST = "/admin/stock";
    private static final String MOVEMENTS = "/admin/stock/mouvements";

    private final IngredientService ingredientService;
    private final StockService stockService;

    @GetMapping
    public String ingredients(@RequestParam(required = false) String q,
                              @RequestParam(defaultValue = "false") boolean alerte,
                              @RequestParam(defaultValue = "0") int page, Model model) {
        List<IngredientResponse> lowStock = ingredientService.findLowStock();
        if (alerte) {
            model.addAttribute("ingredients", lowStock);
        } else {
            var result = ingredientService.search(q, PageRequest.of(Math.max(page, 0), 20, Sort.by("name")));
            model.addAttribute("page", result);
            model.addAttribute("ingredients", result.content());
        }
        model.addAttribute("lowStock", lowStock);
        model.addAttribute("q", q);
        model.addAttribute("alerte", alerte);
        if (!model.containsAttribute("movementForm")) {
            model.addAttribute("movementForm", new MovementForm());
        }
        model.addAttribute("allIngredients", allIngredients());
        return "admin/stock/ingredients";
    }

    @GetMapping("/mouvements")
    public String movements(@RequestParam(required = false) Long ingredient,
                            @RequestParam(required = false) MovementType type,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate du,
                            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate au,
                            @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", stockService.searchMovements(ingredient, type, du, au,
                PageRequest.of(Math.max(page, 0), 20, Sort.by(Sort.Direction.DESC, "movementDate", "id"))));
        model.addAttribute("ingredient", ingredient);
        model.addAttribute("type", type);
        model.addAttribute("du", du);
        model.addAttribute("au", au);
        model.addAttribute("allIngredients", allIngredients());
        if (!model.containsAttribute("movementForm")) {
            MovementForm form = new MovementForm();
            form.setIngredientId(ingredient);
            model.addAttribute("movementForm", form);
        }
        return "admin/stock/movements";
    }

    /** Entrée ou sortie de stock ; en cas d'erreur, le formulaire est réaffiché avec la saisie. */
    @PostMapping("/mouvements")
    public String recordMovement(@Valid @ModelAttribute("movementForm") MovementForm form, BindingResult result,
                                 @RequestParam(required = false) String back, RedirectAttributes redirect) {
        StockMovementResponse[] saved = new StockMovementResponse[1];
        if (AdminSupport.save(result, () -> saved[0] = stockService.recordMovement(form.toRequest()))) {
            StockMovementResponse m = saved[0];
            redirect.addFlashAttribute("success", (m.type() == MovementType.ENTREE ? "Entrée" : "Sortie") + " de "
                    + m.quantity().stripTrailingZeros().toPlainString().replace('.', ',') + " " + m.unit()
                    + " de « " + m.ingredientName() + " » enregistrée.");
        } else {
            redirect.addFlashAttribute("org.springframework.validation.BindingResult.movementForm", result);
            redirect.addFlashAttribute("movementForm", form);
            redirect.addFlashAttribute("error", result.hasGlobalErrors()
                    ? result.getGlobalError().getDefaultMessage() : "Vérifiez le mouvement de stock saisi.");
        }
        return AdminSupport.back(back, MOVEMENTS);
    }

    @GetMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String newIngredient(Model model) {
        model.addAttribute("form", new IngredientForm());
        model.addAttribute("ingredient", null);
        return "admin/stock/form";
    }

    @PostMapping("/nouveau")
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@Valid @ModelAttribute("form") IngredientForm form, BindingResult result, Model model,
                         RedirectAttributes redirect) {
        if (AdminSupport.save(result, () -> ingredientService.create(form.toRequest()))) {
            redirect.addFlashAttribute("success", "Ingrédient « " + form.getName().trim() + " » ajouté.");
            redirect.addAttribute("q", form.getName().trim());
            return "redirect:" + LIST;
        }
        model.addAttribute("ingredient", null);
        return "admin/stock/form";
    }

    @GetMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String edit(@PathVariable Long id, Model model) {
        IngredientResponse ingredient = ingredientService.findById(id);
        model.addAttribute("form", IngredientForm.from(ingredient));
        model.addAttribute("ingredient", ingredient);
        return "admin/stock/form";
    }

    @PostMapping("/{id}/modifier")
    @PreAuthorize("hasRole('ADMIN')")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") IngredientForm form, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        IngredientResponse ingredient = ingredientService.findById(id);
        if (AdminSupport.save(result, () -> ingredientService.update(id, form.toRequest()))) {
            redirect.addFlashAttribute("success", "Ingrédient « " + form.getName().trim() + " » enregistré.");
            return "redirect:" + LIST;
        }
        model.addAttribute("ingredient", ingredient);
        return "admin/stock/form";
    }

    @PostMapping("/{id}/supprimer")
    @PreAuthorize("hasRole('ADMIN')")
    public String delete(@PathVariable Long id, RedirectAttributes redirect) {
        boolean deleted = AdminSupport.attempt(redirect, () -> {
            String name = ingredientService.findById(id).name();
            ingredientService.delete(id);
            return "Ingrédient « " + name + " » supprimé.";
        });
        return "redirect:" + (deleted ? LIST : LIST + "/" + id + "/modifier");
    }

    private List<IngredientResponse> allIngredients() {
        return ingredientService.search(null, PageRequest.of(0, 1000, Sort.by("name"))).content();
    }
}
