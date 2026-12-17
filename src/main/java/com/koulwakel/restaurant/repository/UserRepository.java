package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.User;
import com.koulwakel.restaurant.entity.enums.RoleName;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    boolean existsByEmail(String email);

    boolean existsByUsernameIgnoreCase(String username);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    /** Connexion par identifiant OU par email (sans tenir compte de la casse). */
    @Query("select u from User u where lower(u.username) = lower(:login) or lower(u.email) = lower(:login)")
    Optional<User> findByLogin(@Param("login") String login);

    /** Requête dérivée traversant la relation ManyToMany : comptes actifs ayant un rôle donné. */
    long countByRolesNameAndEnabledTrue(RoleName role);

    /** Recherche des comptes : texte (identifiant, email, nom), rôle et état facultatifs. */
    @Query("""
            select distinct u from User u left join u.roles r
            where (:role is null or r.name = :role)
              and (:enabled is null or u.enabled = :enabled)
              and (:query is null
                   or lower(u.username) like lower(concat('%', :query, '%'))
                   or lower(u.email) like lower(concat('%', :query, '%'))
                   or lower(u.fullName) like lower(concat('%', :query, '%')))
            """)
    Page<User> search(@Param("query") String query,
                      @Param("role") RoleName role,
                      @Param("enabled") Boolean enabled,
                      Pageable pageable);
}
