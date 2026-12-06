package com.harmoni.pos.menu.model.dto.inventory;

import com.harmoni.pos.menu.model.InventoryItemType;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * One SKU or customization option in a stock reservation.
 */
@Data
public class ReservationItemDto {

    @NotNull
    private InventoryItemType itemType;

    @NotNull
    private Integer itemId;

    @NotNull
    private BigDecimal quantity;
}
