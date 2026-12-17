package com.koulwakel.restaurant.service;

import com.koulwakel.restaurant.dto.table.DiningTableRequest;
import com.koulwakel.restaurant.dto.table.DiningTableResponse;
import com.koulwakel.restaurant.entity.DiningTable;
import com.koulwakel.restaurant.entity.enums.TableStatus;
import com.koulwakel.restaurant.exception.BusinessException;
import com.koulwakel.restaurant.exception.DuplicateResourceException;
import com.koulwakel.restaurant.exception.ResourceNotFoundException;
import com.koulwakel.restaurant.repository.DiningTableRepository;
import com.koulwakel.restaurant.repository.OrderRepository;
import com.koulwakel.restaurant.repository.ReservationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class DiningTableService {

    private final DiningTableRepository tableRepository;
    private final ReservationRepository reservationRepository;
    private final OrderRepository orderRepository;

    @Transactional(readOnly = true)
    public List<DiningTableResponse> findAll(TableStatus status) {
        List<DiningTable> tables = status == null
                ? tableRepository.findAllByOrderByNumberAsc()
                : tableRepository.findByStatusOrderByNumberAsc(status);
        return tables.stream().map(DiningTableResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public DiningTableResponse findById(Long id) {
        return DiningTableResponse.from(getEntity(id));
    }

    public DiningTableResponse create(DiningTableRequest request) {
        if (tableRepository.existsByNumber(request.number())) {
            throw new DuplicateResourceException("La table n°" + request.number() + " existe déjà.");
        }
        DiningTable table = new DiningTable();
        apply(table, request);
        return DiningTableResponse.from(tableRepository.save(table));
    }

    public DiningTableResponse update(Long id, DiningTableRequest request) {
        DiningTable table = getEntity(id);
        if (tableRepository.existsByNumberAndIdNot(request.number(), id)) {
            throw new DuplicateResourceException("La table n°" + request.number() + " existe déjà.");
        }
        apply(table, request);
        return DiningTableResponse.from(table);
    }

    public DiningTableResponse updateStatus(Long id, TableStatus status) {
        DiningTable table = getEntity(id);
        table.setStatus(status);
        return DiningTableResponse.from(table);
    }

    /** Une table liée à des réservations ou commandes est conservée : on la passe HORS_SERVICE. */
    public void delete(Long id) {
        DiningTable table = getEntity(id);
        long reservations = reservationRepository.countByTableId(id);
        long orders = orderRepository.countByTableId(id);
        if (reservations > 0 || orders > 0) {
            throw new BusinessException("La table n°" + table.getNumber() + " est liée à " + reservations
                    + (reservations > 1 ? " réservations" : " réservation") + " et " + orders
                    + (orders > 1 ? " commandes" : " commande") + " : passez-la « Hors service » plutôt que de la supprimer.");
        }
        tableRepository.delete(table);
    }

    DiningTable getEntity(Long id) {
        return tableRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Table", id));
    }

    private void apply(DiningTable table, DiningTableRequest request) {
        table.setNumber(request.number());
        table.setCapacity(request.capacity());
        table.setLocation(request.location().trim());
        if (request.status() != null) {
            table.setStatus(request.status());
        }
    }
}
