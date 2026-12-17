package com.koulwakel.restaurant.controller.api;

import com.koulwakel.restaurant.dto.common.PageResponse;
import com.koulwakel.restaurant.dto.contact.ContactMessageResponse;
import com.koulwakel.restaurant.service.ContactMessageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Messages reçus par le formulaire de contact du site (envoi : page publique /contact). */
@Tag(name = "10. Messages de contact")
@RestController
@RequestMapping("/api/contact-messages")
@RequiredArgsConstructor
public class ContactMessageApiController {

    private final ContactMessageService contactMessageService;

    @Operation(summary = "Lister les messages", description = "handled=false : messages à traiter ; sans paramètre : tous.")
    @GetMapping
    public PageResponse<ContactMessageResponse> search(
            @RequestParam(required = false) Boolean handled,
            @ParameterObject @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return contactMessageService.search(handled, pageable);
    }

    @Operation(summary = "Consulter un message")
    @GetMapping("/{id}")
    public ContactMessageResponse findById(@PathVariable Long id) {
        return contactMessageService.findById(id);
    }

    @Operation(summary = "Marquer un message comme traité (ou non traité)")
    @PatchMapping("/{id}/handled")
    public ContactMessageResponse markHandled(@PathVariable Long id, @RequestParam(defaultValue = "true") boolean handled) {
        return contactMessageService.markHandled(id, handled);
    }

    @Operation(summary = "Supprimer un message")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        contactMessageService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
