package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.contact.ContactMessageRequest;
import com.koulwakel.restaurant.dto.contact.ContactMessageResponse;
import com.koulwakel.restaurant.entity.ContactMessage;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.ContactMessageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static com.koulwakel.restaurant.service.CategoryService.blankToNull;

/** Messages du formulaire de contact : enregistrement (site public) puis suivi par le personnel. */
@Service
@RequiredArgsConstructor
@Transactional
public class ContactMessageService {

    /** Sujets proposés dans le formulaire de contact. */
    public static final List<String> SUBJECTS = List.of(
            "Réservation de groupe ou événement", "Commande ou livraison", "Allergies et régimes alimentaires",
            "Avis sur votre visite", "Recrutement", "Autre demande");

    private final ContactMessageRepository repository;

    public ContactMessageResponse create(ContactMessageRequest request) {
        ContactMessage message = ContactMessage.builder()
                .fullName(request.getFullName().trim())
                .email(request.getEmail().trim().toLowerCase())
                .phone(blankToNull(request.getPhone()))
                .subject(request.getSubject().trim())
                .message(request.getMessage().trim())
                .build();
        return ContactMessageResponse.from(repository.save(message));
    }

    /** Messages du plus récent au plus ancien ; {@code handled} null = tous. */
    @Transactional(readOnly = true)
    public PageResponse<ContactMessageResponse> search(Boolean handled, Pageable pageable) {
        return PageResponse.of((handled == null ? repository.findAll(pageable) : repository.findByHandled(handled, pageable))
                .map(ContactMessageResponse::from));
    }

    @Transactional(readOnly = true)
    public ContactMessageResponse findById(Long id) {
        return ContactMessageResponse.from(getEntity(id));
    }

    @Transactional(readOnly = true)
    public long countUnhandled() {
        return repository.countByHandledFalse();
    }

    public ContactMessageResponse markHandled(Long id, boolean handled) {
        ContactMessage message = getEntity(id);
        message.setHandled(handled);
        message.setHandledAt(handled ? LocalDateTime.now() : null);
        return ContactMessageResponse.from(message);
    }

    public void delete(Long id) {
        repository.delete(getEntity(id));
    }

    private ContactMessage getEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Message", id));
    }
}
