package com.harmoni.pos.menu.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Data;

/**
 * Request body for changing a table's lifecycle status.
 */
@Data
public class TableStatusDto {

    /**
     * Target status: AVAILABLE, OCCUPIED, RESERVED or BILL_REQUESTED.
     */
    @NotBlank(message = "{validation.table.status.NotBlank}")
    private String status;

    /**
     * Optional guest count to record when seating or reserving.
     */
    @PositiveOrZero(message = "{validation.table.guestCount.PositiveOrZero}")
    private Integer guestCount;

    /**
     * Optional cashier note describing why the status changed.
     */
    private String reason;
}
