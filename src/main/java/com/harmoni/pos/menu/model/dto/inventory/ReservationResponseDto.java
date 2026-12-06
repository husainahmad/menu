package com.harmoni.pos.menu.model.dto.inventory;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of a reservation request.
 */
@Data
public class ReservationResponseDto {

    private boolean reserved;
    private List<ReservationItemDto> backordered = new ArrayList<>();
    private List<ReservationItemDto> unavailable = new ArrayList<>();
}
