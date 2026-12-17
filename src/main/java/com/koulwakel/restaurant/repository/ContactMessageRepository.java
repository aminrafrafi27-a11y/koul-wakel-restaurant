package com.koulwakel.restaurant.repository;

import com.koulwakel.restaurant.entity.ContactMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface ContactMessageRepository extends JpaRepository<ContactMessage, Long> {

    Page<ContactMessage> findByHandled(boolean handled, Pageable pageable);

    long countByHandledFalse();
}
