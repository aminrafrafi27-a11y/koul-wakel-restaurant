package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.user.PasswordResetRequest;
import com.koulwakel.restaurant.dto.user.UserCreateRequest;
import com.koulwakel.restaurant.dto.user.UserResponse;
import com.koulwakel.restaurant.dto.user.UserUpdateRequest;
import com.koulwakel.restaurant.entity.Customer;
import com.koulwakel.restaurant.entity.DeliveryPerson;
import com.koulwakel.restaurant.entity.Role;
import com.koulwakel.restaurant.entity.User;
import com.koulwakel.restaurant.entity.enums.RoleName;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.InvalidRequestException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.CustomerRepository;
import com.koulwakel.restaurant.repository.DeliveryPersonRepository;
import com.koulwakel.restaurant.repository.RoleRepository;
import com.koulwakel.restaurant.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Gestion des comptes par l'administrateur : rôles, activation, rattachement aux fiches client / livreur,
 * réinitialisation du mot de passe.
 * <p>
 * Garde-fous : un administrateur ne peut ni se désactiver, ni se retirer le rôle ADMIN, ni supprimer son
 * propre compte, et il reste toujours au moins un administrateur actif.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class UserAdminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CustomerRepository customerRepository;
    private final DeliveryPersonRepository deliveryPersonRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String query, RoleName role, Boolean enabled, Pageable pageable) {
        Page<User> page = userRepository.search(blankToNull(query), role, enabled, pageable);
        List<Long> ids = page.getContent().stream().map(User::getId).toList();
        // Fiches rattachées chargées en deux requêtes pour toute la page (pas de N+1)
        Map<Long, Customer> customers = ids.isEmpty() ? Map.of() : customerRepository.findByUserIdIn(ids).stream()
                .collect(Collectors.toMap(c -> c.getUser().getId(), Function.identity()));
        Map<Long, DeliveryPerson> couriers = ids.isEmpty() ? Map.of() : deliveryPersonRepository.findByUserIdIn(ids).stream()
                .collect(Collectors.toMap(p -> p.getUser().getId(), Function.identity()));
        return PageResponse.of(page.map(u -> UserResponse.from(u, customers.get(u.getId()), couriers.get(u.getId()))));
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id) {
        return toResponse(getUser(id));
    }

    public UserResponse create(UserCreateRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("L'identifiant « " + username + " » est déjà utilisé.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'email " + email + ".");
        }
        PasswordPolicy.check(request.password());
        User user = userRepository.save(User.builder()
                .username(username)
                .email(email)
                .fullName(request.fullName().trim())
                .password(passwordEncoder.encode(request.password()))
                .enabled(request.enabled() == null || request.enabled())
                .roles(roles(request.roles()))
                .build());
        applyLinks(user, request.roles(), request.customerId(), request.deliveryPersonId());
        return toResponse(user);
    }

    public UserResponse update(Long id, UserUpdateRequest request, Long currentUserId) {
        User user = getUser(id);
        String email = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'email " + email + ".");
        }
        boolean self = id.equals(currentUserId);
        if (self && !request.enabled()) {
            throw new BusinessException("Vous ne pouvez pas désactiver votre propre compte.");
        }
        if (self && !request.roles().contains(RoleName.ADMIN)) {
            throw new BusinessException("Vous ne pouvez pas retirer le rôle Administrateur de votre propre compte.");
        }
        boolean losesAdmin = isActiveAdmin(user) && (!request.enabled() || !request.roles().contains(RoleName.ADMIN));
        if (losesAdmin) {
            requireAnotherActiveAdmin();
        }
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setEnabled(request.enabled());
        user.getRoles().clear();
        user.getRoles().addAll(roles(request.roles()));
        applyLinks(user, request.roles(), request.customerId(), request.deliveryPersonId());
        return toResponse(user);
    }

    public void resetPassword(Long id, PasswordResetRequest request) {
        User user = getUser(id);
        PasswordPolicy.check(request.newPassword());
        user.setPassword(passwordEncoder.encode(request.newPassword()));
    }

    /** Supprime le compte ; les fiches client / livreur et leur historique sont conservées (lien retiré). */
    public void delete(Long id, Long currentUserId) {
        User user = getUser(id);
        if (id.equals(currentUserId)) {
            throw new BusinessException("Vous ne pouvez pas supprimer votre propre compte.");
        }
        if (isActiveAdmin(user)) {
            requireAnotherActiveAdmin();
        }
        customerRepository.findByUserId(id).ifPresent(c -> c.setUser(null));
        deliveryPersonRepository.findByUserId(id).ifPresent(p -> p.setUser(null));
        userRepository.flush();
        userRepository.delete(user);
    }

    // ----------------------------------------------------------------- Règles

    /**
     * Un compte CUSTOMER doit être rattaché à une fiche client, un compte DELIVERY_PERSON à une fiche livreur.
     * Sans identifiant fourni, le rattachement actuel est conservé ; un rôle retiré défait le rattachement.
     */
    private void applyLinks(User user, Set<RoleName> roles, Long customerId, Long deliveryPersonId) {
        Customer currentCustomer = customerRepository.findByUserId(user.getId()).orElse(null);
        if (roles.contains(RoleName.CUSTOMER)) {
            Long targetId = customerId != null ? customerId : currentCustomer != null ? currentCustomer.getId() : null;
            if (targetId == null) {
                throw new InvalidRequestException("Un compte client doit être rattaché à une fiche client (customerId).");
            }
            Customer target = customerRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Client", targetId));
            if (target.getUser() != null && !target.getUser().getId().equals(user.getId())) {
                throw new BusinessException("Le client " + target.getFullName() + " est déjà rattaché au compte « "
                        + target.getUser().getUsername() + " ».");
            }
            if (currentCustomer != null && !currentCustomer.getId().equals(targetId)) {
                currentCustomer.setUser(null);
                customerRepository.flush(); // libère la contrainte d'unicité avant le nouveau rattachement
            }
            target.setUser(user);
        } else if (customerId != null) {
            throw new InvalidRequestException("customerId n'est accepté qu'avec le rôle CUSTOMER.");
        } else if (currentCustomer != null) {
            currentCustomer.setUser(null);
        }

        DeliveryPerson currentCourier = deliveryPersonRepository.findByUserId(user.getId()).orElse(null);
        if (roles.contains(RoleName.DELIVERY_PERSON)) {
            Long targetId = deliveryPersonId != null ? deliveryPersonId
                    : currentCourier != null ? currentCourier.getId() : null;
            if (targetId == null) {
                throw new InvalidRequestException("Un compte livreur doit être rattaché à une fiche livreur (deliveryPersonId).");
            }
            DeliveryPerson target = deliveryPersonRepository.findById(targetId)
                    .orElseThrow(() -> new ResourceNotFoundException("Livreur", targetId));
            if (target.getUser() != null && !target.getUser().getId().equals(user.getId())) {
                throw new BusinessException("Le livreur " + target.getFullName() + " est déjà rattaché au compte « "
                        + target.getUser().getUsername() + " ».");
            }
            if (currentCourier != null && !currentCourier.getId().equals(targetId)) {
                currentCourier.setUser(null);
                deliveryPersonRepository.flush();
            }
            target.setUser(user);
        } else if (deliveryPersonId != null) {
            throw new InvalidRequestException("deliveryPersonId n'est accepté qu'avec le rôle DELIVERY_PERSON.");
        } else if (currentCourier != null) {
            currentCourier.setUser(null);
        }
    }

    private boolean isActiveAdmin(User user) {
        return user.isEnabled() && user.getRoles().stream().anyMatch(r -> r.getName() == RoleName.ADMIN);
    }

    private void requireAnotherActiveAdmin() {
        if (userRepository.countByRolesNameAndEnabledTrue(RoleName.ADMIN) <= 1) {
            throw new BusinessException("Il doit rester au moins un administrateur actif.");
        }
    }

    private Set<Role> roles(Set<RoleName> names) {
        Set<Role> roles = new HashSet<>();
        for (RoleName name : names) {
            roles.add(roleRepository.findByName(name)
                    .orElseThrow(() -> new IllegalStateException("Rôle absent de la base : " + name)));
        }
        return roles;
    }

    private UserResponse toResponse(User user) {
        return UserResponse.from(user, customerRepository.findByUserId(user.getId()).orElse(null),
                deliveryPersonRepository.findByUserId(user.getId()).orElse(null));
    }

    private User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }
}
