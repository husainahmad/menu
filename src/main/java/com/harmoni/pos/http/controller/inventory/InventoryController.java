package com.harmoni.pos.http.controller.inventory;

import com.harmoni.pos.business.service.inventory.InventoryService;
import com.harmoni.pos.component.CallerScopeContext;
import com.harmoni.pos.http.response.RestAPIResponse;
import com.harmoni.pos.menu.model.InventoryItemType;
import com.harmoni.pos.menu.model.StockMovement;
import com.harmoni.pos.menu.model.dto.inventory.AdjustStockRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.OversellPolicyRequestDto;
import com.harmoni.pos.menu.model.dto.inventory.UpdateTrackingRequestDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Inventory administration for the dashboard.
 */
@RestController
@RequestMapping("/api/v1/inventory")
@RequiredArgsConstructor
@Slf4j
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping
    @PreAuthorize("hasAnyAuthority('inventory:read', 'catalog:read', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> list(
            @RequestParam Integer storeId,
            @RequestParam(required = false) InventoryItemType itemType,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String afterType,
            @RequestParam(required = false) Integer afterId,
            @RequestParam(required = false) Integer limit) {
        CallerScopeContext.current().requireStore(storeId);
        return ok(inventoryService.list(storeId, itemType, search, status, afterType, afterId, limit));
    }

    @GetMapping("/movements")
    @PreAuthorize("hasAnyAuthority('inventory:read', 'catalog:read', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> movements(
            @RequestParam Integer storeId,
            @RequestParam(required = false) InventoryItemType itemType,
            @RequestParam(required = false) Integer itemId,
            @RequestParam(required = false) Integer limit) {
        CallerScopeContext.current().requireStore(storeId);
        return ok(inventoryService.movements(storeId, itemType, itemId, limit));
    }

    @PostMapping("/adjust")
    @PreAuthorize("hasAnyAuthority('inventory:write', 'catalog:write', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> adjust(
            @RequestHeader(value = "X-Username", required = false) String username,
            @Valid @RequestBody AdjustStockRequestDto request) {
        CallerScopeContext.current().requireStore(request.getStoreId());
        StockMovement movement = inventoryService.adjust(request, username);
        log.debug("Inventory adjusted store={} item={}:{} by {}",
                request.getStoreId(), request.getItemType(), request.getItemId(), username);
        return ok(movement);
    }

    @PutMapping("/tracking")
    @PreAuthorize("hasAnyAuthority('inventory:write', 'catalog:write', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> tracking(
            @RequestHeader(value = "X-Username", required = false) String username,
            @Valid @RequestBody UpdateTrackingRequestDto request) {
        CallerScopeContext.current().requireStore(request.getStoreId());
        inventoryService.updateTracking(request, username);
        return ok(null);
    }

    @PutMapping("/oversell-policy")
    @PreAuthorize("hasAnyAuthority('inventory:write', 'catalog:write', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> oversellPolicy(
            @Valid @RequestBody OversellPolicyRequestDto request) {
        CallerScopeContext.current().requireStore(request.getStoreId());
        inventoryService.updateOversellPolicy(request);
        return ok(null);
    }

    private static ResponseEntity<RestAPIResponse> ok(Object data) {
        return new ResponseEntity<>(RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(data)
                .error(null)
                .build(), HttpStatus.OK);
    }
}
