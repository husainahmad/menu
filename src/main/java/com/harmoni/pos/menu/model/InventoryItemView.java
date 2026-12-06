package com.harmoni.pos.menu.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;

/**
 * One catalogue item joined to its stock row for the inventory screen.
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InventoryItemView {

    private String itemType;
    private Integer itemId;
    private String itemName;
    private String groupName;
    private Long stockId;
    private Boolean tracked;
    private BigDecimal quantity;
    private BigDecimal reservedQuantity;
    private BigDecimal reorderLevel;
    private Boolean allowBackorderOverride;
}
