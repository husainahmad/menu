package com.harmoni.pos.menu.model.dto.inventory;

import com.harmoni.pos.menu.model.InventoryItemType;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Enables/disables inventory tracking for one catalogue item at one store.
 */
@Data
public class UpdateTrackingRequestDto {

    @NotNull
    private Integer storeId;

    @NotNull
    private InventoryItemType itemType;

    @NotNull
    private Integer itemId;

    @NotNull
    private Boolean tracked;

    /**
     * Initial or updated on-hand quantity. When {@code null} the existing value is kept.
     */
    private BigDecimal quantity;

    private BigDecimal reorderLevel;

    /**
     * Per-item override. {@code null} inherits the store's oversell policy.
     */
    private Boolean allowBackorder;
}
