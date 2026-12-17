package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.account.AccountResponse;
import com.koulwakel.restaurant.dto.account.ChangePasswordRequest;
import com.koulwakel.restaurant.dto.account.ProfileRequest;
import com.koulwakel.restaurant.dto.account.RegisterRequest;
import com.koulwakel.restaurant.dto.customer.CustomerResponse;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/**
 * Comptes en libre-service : inscription des clients, profil, changement de mot de passe,
 * et résolution des fiches client / livreur du compte connecté (espaces personnels).
 */
@Service
@RequiredArgsConstructor
@Transactional
public class AccountService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CustomerRepository customerRepository;
    private final DeliveryPersonRepository deliveryPersonRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Crée un compte CUSTOMER et sa fiche client. Si le restaurant connaît déjà ce client (commandes ou
     * réservations passées sans compte, même email), sa fiche est rattachée au compte à condition que le
     * téléphone corresponde aussi (voir {@link #claimGuestCustomer}).
     */
    public AccountResponse register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim().toLowerCase();
        PasswordPolicy.check(request.getPassword());
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("L'identifiant « " + username + " » est déjà utilisé.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un compte existe déjà avec l'email " + email + ".");
        }
        Customer customer = customerRepository.findByEmailIgnoreCase(email)
                .map(existing -> claimGuestCustomer(existing, request.getPhone()))
                .orElseGet(() -> Customer.builder()
                        .firstName(request.getFirstName().trim())
                        .lastName(request.getLastName().trim())
                        .email(email)
                        .phone(request.getPhone().trim())
                        .build());

        User user = userRepository.save(User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .fullName(request.getFirstName().trim() + " " + request.getLastName().trim())
                .enabled(true)
                .roles(new HashSet<>(Set.of(role(RoleName.CUSTOMER))))
                .build());
        customer.setUser(user);
        customer = customerRepository.save(customer);
        return AccountResponse.from(user, customer.getId(), null);
    }

    @Transactional(readOnly = true)
    public AccountResponse me(Long userId) {
        User user = getUser(userId);
        Long customerId = customerRepository.findByUserId(userId).map(Customer::getId).orElse(null);
        Long deliveryPersonId = deliveryPersonRepository.findByUserId(userId).map(DeliveryPerson::getId).orElse(null);
        return AccountResponse.from(user, customerId, deliveryPersonId);
    }

    public void changePassword(Long userId, ChangePasswordRequest request) {
        User user = getUser(userId);
        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new InvalidRequestException("Le mot de passe actuel est incorrect.");
        }
        if (request.getNewPassword().equals(request.getCurrentPassword())) {
            throw new InvalidRequestException("Le nouveau mot de passe doit être différent de l'actuel.");
        }
        PasswordPolicy.check(request.getNewPassword());
        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
    }

    /** Fiche client complète du compte connecté (pré-remplissage des formulaires). */
    @Transactional(readOnly = true)
    public CustomerResponse customerProfile(Long userId) {
        return CustomerResponse.from(requireCustomer(userId));
    }

    /** Mise à jour des coordonnées du client ; le nom affiché du compte suit le nom de la fiche. */
    public CustomerResponse updateProfile(Long userId, ProfileRequest request) {
        Customer customer = requireCustomer(userId);
        customer.setFirstName(request.getFirstName().trim());
        customer.setLastName(request.getLastName().trim());
        customer.setPhone(request.getPhone().trim());
        customer.setAddress(blankToNull(request.getAddress()));
        getUser(userId).setFullName(customer.getFullName());
        return CustomerResponse.from(customer);
    }

    private Customer requireCustomer(Long userId) {
        return customerRepository.findByUserId(userId)
                .orElseThrow(() -> new BusinessException("Aucune fiche client n'est rattachée à ce compte."));
    }

    /** Fiche client du compte connecté (espace client). */
    @Transactional(readOnly = true)
    public Long requireCustomerId(Long userId) {
        return customerRepository.findByUserId(userId).map(Customer::getId)
                .orElseThrow(() -> new BusinessException("Aucune fiche client n'est rattachée à ce compte."));
    }

    /** Fiche livreur du compte connecté (espace livreur). */
    @Transactional(readOnly = true)
    public Long requireDeliveryPersonId(Long userId) {
        return deliveryPersonRepository.findByUserId(userId).map(DeliveryPerson::getId)
                .orElseThrow(() -> new BusinessException("Aucune fiche livreur n'est rattachée à ce compte."));
    }

    /**
     * Sans serveur de messagerie, l'email ne peut pas être vérifié : pour ne pas exposer l'historique
     * (adresse, commandes) d'un tiers, la fiche existante n'est rattachée que si le téléphone correspond.
     */
    private Customer claimGuestCustomer(Customer existing, String phone) {
        if (existing.getUser() != null) {
            throw new DuplicateResourceException("Un compte existe déjà avec cet email.");
        }
        if (!digits(existing.getPhone()).equals(digits(phone))) {
            throw new BusinessException("Cet email est déjà connu du restaurant : indiquez le numéro de téléphone "
                    + "utilisé lors de vos commandes ou réservations, ou contactez-nous.");
        }
        return existing;
    }

    private static String digits(String phone) {
        return phone == null ? "" : phone.replaceAll("\\D", "");
    }

    private Role role(RoleName name) {
        return roleRepository.findByName(name)
                .orElseThrow(() -> new IllegalStateException("Rôle absent de la base : " + name));
    }

    private User getUser(Long id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Utilisateur", id));
    }
}
