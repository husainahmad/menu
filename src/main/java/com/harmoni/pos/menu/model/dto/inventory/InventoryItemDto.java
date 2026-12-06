package com.harmoni.pos.menu.model.dto.inventory;

import lombok.Data;

import java.math.BigDecimal;

/**
 * One inventory row enriched with the effective oversell decision and status.
 */
@Data
public class InventoryItemDto {

    private String itemType;
    private Integer itemId;
    private String itemName;
    private String groupName;
    private boolean tracked;
    private BigDecimal quantity;
    private BigDecimal reservedQuantity;
    private BigDecimal availableQuantity;
    private BigDecimal reorderLevel;
    private boolean allowBackorder;
    private Boolean allowBackorderOverride;
    private boolean outOfStock;
    private boolean orderable;
    private String status;
}
