package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByEmailIgnoreCase(String email);

    /** Client invité (sans email) ayant ce numéro de téléphone. */
    Optional<Customer> findFirstByPhoneAndEmailIsNull(String phone);

    Optional<Customer> findByUserUsername(String username);

    /** Fiche client rattachée à un compte utilisateur. */
    Optional<Customer> findByUserId(Long userId);

    /** Fiches client de plusieurs comptes en une requête (liste des utilisateurs). */
    List<Customer> findByUserIdIn(Collection<Long> userIds);

    /** Nouveaux clients sur une période [start, end[. */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime start, LocalDateTime end);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /** Recherche par nom complet, email ou téléphone (filtre facultatif). */
    @Query("""
            select c from Customer c
            where :query is null
               or lower(concat(c.firstName, ' ', c.lastName)) like lower(concat('%', :query, '%'))
               or lower(c.email) like lower(concat('%', :query, '%'))
               or c.phone like concat('%', :query, '%')
            """)
    Page<Customer> search(@Param("query") String query, Pageable pageable);
}
