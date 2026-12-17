package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.dto.menu.CategoryResponse;
import com.koulwakel.restaurant.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    /** JPQL : jointure externe + GROUP BY + COUNT, projetée directement dans un DTO. */
    @Query("""
            select new com.koulwakel.restaurant.dto.menu.CategoryResponse(
                c.id, c.name, c.description, c.imageUrl, c.displayOrder, count(d))
            from Category c left join c.dishes d
            group by c.id, c.name, c.description, c.imageUrl, c.displayOrder
            order by c.displayOrder, c.name
            """)
    List<CategoryResponse> findAllWithDishCount();
}
