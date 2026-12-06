package com.harmoni.pos.menu.model.dto.inventory;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * Inventory screen payload: the store policy plus the item rows.
 */
@Data
public class InventoryListResponseDto {

    private Integer storeId;
    private String oversellPolicy;
    private List<InventoryItemDto> items = new ArrayList<>();
    private String nextCursor;
    private boolean hasMore;
}
