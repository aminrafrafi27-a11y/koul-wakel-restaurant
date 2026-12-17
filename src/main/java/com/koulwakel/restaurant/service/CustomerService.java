package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.customer.CustomerRequest;
import com.koulwakel.restaurant.dto.customer.CustomerResponse;
import com.koulwakel.restaurant.entity.Customer;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.CustomerRepository;
import com.koulwakel.restaurant.repository.OrderRepository;
import com.koulwakel.restaurant.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

@Service
@RequiredArgsConstructor
@Transactional
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final ReservationRepository reservationRepository;

    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(String query, Pageable pageable) {
        return PageResponse.of(customerRepository.search(blankToNull(query), pageable).map(CustomerResponse::from));
    }

    @Transactional(readOnly = true)
    public CustomerResponse findById(Long id) {
        return CustomerResponse.from(getEntity(id));
    }

    public CustomerResponse create(CustomerRequest request) {
        String email = normalizeEmail(request.email());
        if (email != null && customerRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Un client avec l'email " + email + " existe déjà.");
        }
        Customer customer = new Customer();
        apply(customer, request);
        return CustomerResponse.from(customerRepository.save(customer));
    }

    public CustomerResponse update(Long id, CustomerRequest request) {
        Customer customer = getEntity(id);
        String email = normalizeEmail(request.email());
        if (email != null && customerRepository.existsByEmailIgnoreCaseAndIdNot(email, id)) {
            throw new DuplicateResourceException("Un client avec l'email " + email + " existe déjà.");
        }
        apply(customer, request);
        return CustomerResponse.from(customer);
    }

    /** Un client ayant des commandes ou des réservations est conservé pour l'historique. */
    public void delete(Long id) {
        Customer customer = getEntity(id);
        long orders = orderRepository.countByCustomerId(id);
        long reservations = reservationRepository.countByCustomerId(id);
        if (orders > 0 || reservations > 0) {
            throw new BusinessException("Le client " + customer.getFullName() + " a " + orders + (orders > 1 ? " commandes" : " commande") + " et "
                    + reservations + (reservations > 1 ? " réservations" : " réservation") + " : il ne peut pas être supprimé.");
        }
        if (customer.getUser() != null) {
            throw new BusinessException("Ce client possède un compte utilisateur : supprimez d'abord le compte.");
        }
        customerRepository.delete(customer);
    }

    /**
     * Retrouve un client par email ou le crée. Utilisé par les réservations et les commandes passées
     * depuis le site, où le client n'a pas forcément de compte.
     * <p>
     * Le téléphone ne sert qu'en second recours, et seulement vers un client SANS email (client invité) :
     * on ne rattache jamais une demande à un client dont l'email est différent de celui fourni.
     * Les coordonnées manquantes d'un client existant sont complétées.
     */
    public Customer findOrCreate(String firstName, String lastName, String email, String phone, String address) {
        String normalizedEmail = normalizeEmail(email);
        Optional<Customer> existing = normalizedEmail != null
                ? customerRepository.findByEmailIgnoreCase(normalizedEmail)
                : Optional.empty();
        if (existing.isEmpty() && phone != null) {
            existing = customerRepository.findFirstByPhoneAndEmailIsNull(phone.trim());
        }
        if (existing.isPresent()) {
            Customer customer = existing.get();
            if (customer.getEmail() == null && normalizedEmail != null) customer.setEmail(normalizedEmail);
            if (blankToNull(customer.getAddress()) == null && blankToNull(address) != null) customer.setAddress(address.trim());
            return customer;
        }
        return customerRepository.save(Customer.builder()
                .firstName(firstName.trim()).lastName(lastName.trim())
                .email(normalizedEmail).phone(phone.trim()).address(blankToNull(address))
                .build());
    }

    public Customer findOrCreate(CustomerRequest request) {
        return findOrCreate(request.firstName(), request.lastName(), request.email(), request.phone(), request.address());
    }

    Customer getEntity(Long id) {
        return customerRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }

    private void apply(Customer customer, CustomerRequest request) {
        customer.setFirstName(request.firstName().trim());
        customer.setLastName(request.lastName().trim());
        customer.setEmail(normalizeEmail(request.email()));
        customer.setPhone(request.phone().trim());
        customer.setAddress(blankToNull(request.address()));
    }

    private static String normalizeEmail(String email) {
        String value = blankToNull(email);
        return value == null ? null : value.toLowerCase();
    }
}
