package com.koulwakel.restaurant.dto.table;

import com.koulwakel.restaurant.entity.DiningTable;
import com.koulwakel.restaurant.entity.enums.TableStatus;

public record DiningTableResponse(
        Long id,
        int number,
        int capacity,
        String location,
        TableStatus status,
        String statusLabel) {

    public static DiningTableResponse from(DiningTable table) {
        return new DiningTableResponse(table.getId(), table.getNumber(), table.getCapacity(), table.getLocation(),
                table.getStatus(), table.getStatus().getLabel());
    }
}
