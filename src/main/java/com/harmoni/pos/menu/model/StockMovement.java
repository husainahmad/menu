package com.harmoni.pos.menu.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.Date;

/**
 * One immutable stock movement. The ledger is the audit trail for every change.
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockMovement {

    private Long id;
    private Integer storeId;
    private InventoryItemType itemType;
    private Integer itemId;
    private StockMovementType movementType;
    private BigDecimal quantityDelta;
    private BigDecimal quantityAfter;
    private String referenceType;
    private String referenceId;
    private String reason;
    private String note;
    private Date createdAt;
    private String createdBy;
}
