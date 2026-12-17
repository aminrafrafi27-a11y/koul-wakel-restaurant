package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.Role;
import com.koulwakel.restaurant.entity.enums.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RoleRepository extends JpaRepository<Role, Long> {

    Optional<Role> findByName(RoleName name);
}
