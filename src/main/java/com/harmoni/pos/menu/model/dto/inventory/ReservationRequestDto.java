package com.harmoni.pos.menu.model.dto.inventory;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Reserves stock for one order or one appended batch.
 */
@Data
public class ReservationRequestDto {

    @NotNull
    private String orderNo;

    /**
     * Zero for an order-level reservation, otherwise the appended batch number.
     */
    private Integer batchNo = 0;

    @NotNull
    private Integer storeId;

    @NotEmpty
    @Valid
    private List<ReservationItemDto> items = new ArrayList<>();
}
