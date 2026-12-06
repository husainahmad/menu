package com.harmoni.pos.menu.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.util.Date;

/**
 * Stock held for an order between confirmation and payment.
 */
@Data
@Accessors(chain = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class StockReservation {

    private Long id;
    private String orderNo;
    private Integer batchNo;
    private Integer storeId;
    private InventoryItemType itemType;
    private Integer itemId;
    private BigDecimal quantity;
    private ReservationStatus status;
    private Boolean backorder;
    private Date expiresAt;
    private Date createdAt;
    private Date updatedAt;
}
