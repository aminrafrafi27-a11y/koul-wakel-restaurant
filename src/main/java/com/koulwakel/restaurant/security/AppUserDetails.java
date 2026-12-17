package com.koulwakel.restaurant.security;

import com.koulwakel.restaurant.entity.Role;
import com.koulwakel.restaurant.entity.User;
import com.koulwakel.restaurant.entity.enums.RoleName;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.Serial;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Utilisateur connecté, conservé dans la session : uniquement des données simples et sérialisables
 * (jamais l'entité JPA). Les rôles deviennent les autorités {@code ROLE_ADMIN}, {@code ROLE_STAFF}, etc.
 */
public class AppUserDetails implements UserDetails, CredentialsContainer {

    @Serial
    private static final long serialVersionUID = 1L;

    private final Long id;
    private final String username;
    private final String fullName;
    private final String email;
    private final boolean enabled;
    private final Set<RoleName> roles;
    private final List<GrantedAuthority> authorities;
    private String password;

    public AppUserDetails(Long id, String username, String password, String fullName, String email,
                          boolean enabled, Set<RoleName> roles) {
        this.id = id;
        this.username = username;
        this.password = password;
        this.fullName = fullName;
        this.email = email;
        this.enabled = enabled;
        this.roles = roles.isEmpty() ? EnumSet.noneOf(RoleName.class) : EnumSet.copyOf(roles);
        this.authorities = this.roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role.name()))
                .toList();
    }

    public static AppUserDetails from(User user) {
        Set<RoleName> roles = user.getRoles().stream().map(Role::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(RoleName.class)));
        return new AppUserDetails(user.getId(), user.getUsername(), user.getPassword(), user.getFullName(),
                user.getEmail(), user.isEnabled(), roles);
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return fullName;
    }

    public String getEmail() {
        return email;
    }

    /** Rôles du compte, dans l'ordre de l'énumération (ADMIN, STAFF, DELIVERY_PERSON, CUSTOMER). */
    public Set<RoleName> getRoles() {
        return Collections.unmodifiableSet(roles);
    }

    public boolean hasRole(RoleName role) {
        return roles.contains(role);
    }

    /** Personnel du restaurant (administrateur ou employé). */
    public boolean isStaffMember() {
        return roles.contains(RoleName.ADMIN) || roles.contains(RoleName.STAFF);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    /** Appelé par Spring Security après l'authentification : le hash ne reste pas en session. */
    @Override
    public void eraseCredentials() {
        this.password = null;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof AppUserDetails other && username.equals(other.username);
    }

    @Override
    public int hashCode() {
        return username.hashCode();
    }

    @Override
    public String toString() {
        return "AppUserDetails[" + username + ", " + roles + "]";
    }
}
