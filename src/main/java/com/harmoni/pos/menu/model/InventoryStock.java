package com.harmoni.pos.menu.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Current stock for one catalogue item at one store.
 *
 * <p>The row is polymorphic: {@link #itemType} decides whether {@link #itemId}
 * names a SKU or a customization option. The absence of a row means the item is
 * untracked and always sellable.</p>
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class InventoryStock {

    private Long id;
    private Integer storeId;
    private InventoryItemType itemType;
    private Integer itemId;
    private Boolean tracked;
    private BigDecimal quantity;
    private BigDecimal reservedQuantity;
    private BigDecimal reorderLevel;
    private Boolean allowBackorder;
    private Integer version;
    private Date updatedAt;
    private String updatedBy;

    /**
     * @return the quantity that can still be sold
     */
    public BigDecimal availableQuantity() {
        BigDecimal onHand = quantity == null ? BigDecimal.ZERO : quantity;
        BigDecimal reserved = reservedQuantity == null ? BigDecimal.ZERO : reservedQuantity;
        return onHand.subtract(reserved);
    }
}
