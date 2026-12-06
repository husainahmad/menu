package com.harmoni.pos.menu.model.dto.inventory;

import com.harmoni.pos.menu.model.InventoryItemType;
import com.harmoni.pos.menu.model.StockAdjustMode;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * A manual stock adjustment from the dashboard.
 */
@Data
public class AdjustStockRequestDto {

    @NotNull
    private Integer storeId;

    @NotNull
    private InventoryItemType itemType;

    @NotNull
    private Integer itemId;

    @NotNull
    private StockAdjustMode mode;

    /**
     * Positive for receive/waste; signed for correction; absolute for set.
     */
    @NotNull
    private BigDecimal quantity;

    private String reason;
    private String note;
}
