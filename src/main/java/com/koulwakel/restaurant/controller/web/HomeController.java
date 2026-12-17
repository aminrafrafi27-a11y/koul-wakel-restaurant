package com.koulwakel.restaurant.controller.web;

import com.koulwakel.restaurant.service.CategoryService;
import com.koulwakel.restaurant.service.DishService;
import com.koulwakel.restaurant.service.SiteService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/** Page d'accueil du site vitrine : catégories, spécialités, plats populaires et chiffres issus de la base. */
@Controller
@RequiredArgsConstructor
public class HomeController {

    private static final int POPULAR_COUNT = 4;

    private final CategoryService categoryService;
    private final DishService dishService;
    private final SiteService siteService;

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("categories", categoryService.findAll());
        model.addAttribute("specialties", dishService.findFeatured());
        model.addAttribute("popular", siteService.popularDishes(POPULAR_COUNT));
        model.addAttribute("popularDays", SiteService.POPULAR_DAYS);
        model.addAttribute("figures", siteService.figures());
        return "public/home";
    }
}
