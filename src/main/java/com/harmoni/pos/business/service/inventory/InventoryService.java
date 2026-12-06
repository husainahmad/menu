package com.harmoni.pos.business.service.inventory;

import com.harmoni.pos.menu.model.InventoryItemType;
import com.harmoni.pos.menu.model.StockMovement;
import com.harmoni.pos.menu.model.dto.inventory.AdjustStockRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.InventoryListResponseDto;
import com.harmoni.pos.menu.model.dto.inventory.OversellPolicyRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.ReservationResponseDto;
import com.harmoni.pos.menu.model.dto.inventory.UpdateTrackingRequestDto;

import java.util.List;

/**
 * Stock, reservations and movement ledger for sellable catalogue items.
 */
public interface InventoryService {

    InventoryListResponseDto list(Integer storeId, InventoryItemType itemType,
                                  String search, String status, String afterType,
                                  Integer afterId, Integer limit);

    List<StockMovement> movements(Integer storeId, InventoryItemType itemType,
                                  Integer itemId, Integer limit);

    StockMovement adjust(AdjustStockRequestDto request, String username);

    void updateTracking(UpdateTrackingRequestDto request, String username);

    void updateOversellPolicy(OversellPolicyRequestDto request);

    ReservationResponseDto reserve(ReservationRequestDto request, String username);

    /**
     * Validates a basket and reserves its stock, flattening SKUs and
     * customization options into the reservation form.
     *
     * @param request  the validated basket
     * @param username the caller, for the movement audit
     * @return the reservation result
     */
    ReservationResponseDto reserveForValidation(
            com.harmoni.pos.menu.model.dto.validation.ValidateOrderItemsRequest request,
            String username);

    void commit(String orderNo, String username);

    void release(String orderNo, Integer batchNo, String username);
}
