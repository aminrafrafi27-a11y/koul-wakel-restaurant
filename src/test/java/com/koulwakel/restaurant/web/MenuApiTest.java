package com.koulwakel.restaurant.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@DisplayName("API de la carte : CRUD des catégories et des plats, erreurs au format JSON")
class MenuApiTest extends IntegrationTest {

    @Test
    @DisplayName("catégorie : création 201, lecture publique, modification, suppression 204 puis 404")
    void categoryCrud() throws Exception {
        String name = "Grillades " + unique();
        long id = id(mvc.perform(withJson(post("/api/categories"),
                        "{\"name\": \"" + name + "\", \"description\": \"Au feu de bois\", \"displayOrder\": 9}")
                        .with(basic("admin")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.dishCount").value(0)));

        mvc.perform(get("/api/categories/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Au feu de bois"));
        mvc.perform(get("/api/categories"))
                .andExpect(jsonPath("$[*].name", hasItem(name)));

        mvc.perform(withJson(put("/api/categories/" + id), "{\"name\": \"" + name + " maison\", \"displayOrder\": 2}")
                        .with(basic("admin")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(name + " maison"))
                .andExpect(jsonPath("$.displayOrder").value(2));

        mvc.perform(delete("/api/categories/" + id).with(basic("admin"))).andExpect(status().isNoContent());
        mvc.perform(get("/api/categories/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.path").value("/api/categories/" + id))
                .andExpect(jsonPath("$.message").isNotEmpty());
    }

    @Test
    @DisplayName("nom déjà utilisé : 409 ; champs invalides : 400 avec le détail par champ")
    void categoryErrors() throws Exception {
        String name = "Soupes " + unique();
        mvc.perform(withJson(post("/api/categories"), "{\"name\": \"" + name + "\"}").with(basic("admin")))
                .andExpect(status().isCreated());
        mvc.perform(withJson(post("/api/categories"), "{\"name\": \"" + name.toUpperCase() + "\"}").with(basic("admin")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        mvc.perform(withJson(post("/api/categories"), "{\"name\": \"\", \"displayOrder\": -1}").with(basic("admin")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Données invalides : vérifiez les champs signalés."))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.displayOrder").value("L'ordre d'affichage doit être positif"));

        mvc.perform(withJson(post("/api/categories"), "{\"name\": ").with(basic("admin")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    @DisplayName("catégorie qui contient des plats : suppression refusée, sauf en déplaçant ses plats")
    void categoryWithDishes() throws Exception {
        long from = id(mvc.perform(withJson(post("/api/categories"), "{\"name\": \"Tajines " + unique() + "\"}")
                .with(basic("admin"))));
        long to = id(mvc.perform(withJson(post("/api/categories"), "{\"name\": \"Plats mijotés " + unique() + "\"}")
                .with(basic("admin"))));
        long dish = id(mvc.perform(withJson(post("/api/dishes"), """
                        {"name": "Tajine d'agneau %s", "description": "Pruneaux et amandes", "available": true, "price": 34.50,
                         "preparationTime": 25, "categoryId": %d}""".formatted(unique(), from))
                        .with(basic("admin")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.price").value(34.5))
                .andExpect(jsonPath("$.available").value(true)));

        mvc.perform(delete("/api/categories/" + from).with(basic("admin")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("contient 1 plat")));
        mvc.perform(delete("/api/categories/" + from).param("reassignTo", String.valueOf(to)).with(basic("admin")))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/dishes/" + dish)).andExpect(jsonPath("$.categoryId").value(to));
    }

    @Test
    @DisplayName("plat : prix négatif refusé ; le personnel change la disponibilité sans pouvoir modifier le plat")
    void dishRules() throws Exception {
        long category = id(mvc.perform(withJson(post("/api/categories"), "{\"name\": \"Salades " + unique() + "\"}")
                .with(basic("admin"))));
        mvc.perform(withJson(post("/api/dishes"),
                        "{\"name\": \"Salade " + unique() + "\", \"available\": true, \"price\": -3, \"preparationTime\": 5, \"categoryId\": " + category + "}")
                        .with(basic("admin")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.price").exists());

        long dish = id(mvc.perform(withJson(post("/api/dishes"),
                "{\"name\": \"Salade méchouia " + unique() + "\", \"available\": true, \"price\": 12, \"preparationTime\": 10, \"categoryId\": "
                        + category + "}").with(basic("admin"))));
        mvc.perform(patch("/api/dishes/" + dish + "/availability").param("available", "false").with(basic("staff")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false));
        mvc.perform(withJson(put("/api/dishes/" + dish),
                        "{\"name\": \"Autre\", \"available\": true, \"price\": 1, \"preparationTime\": 1, \"categoryId\": " + category + "}")
                        .with(basic("staff")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/dishes").param("available", "true").param("size", "200"))
                .andExpect(jsonPath("$.content[*].id", not(hasItem((int) dish))));
    }
}
