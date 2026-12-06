package com.harmoni.pos.http.controller.inventory;

import com.harmoni.pos.business.service.inventory.InventoryService;
import com.harmoni.pos.component.CallerScopeContext;
import com.harmoni.pos.http.response.RestAPIResponse;
import com.harmoni.pos.menu.model.dto.inventory.ReservationRequestDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * Service-to-service inventory endpoints used by the order service.
 */
@RestController
@RequestMapping("/internal/v1/inventory")
@RequiredArgsConstructor
@Slf4j
public class InternalInventoryController {

    private final InventoryService inventoryService;

    @PostMapping("/reserve")
    public ResponseEntity<RestAPIResponse> reserve(
            @RequestHeader(value = "X-Username", required = false) String username,
            @Valid @RequestBody ReservationRequestDto request) {
        CallerScopeContext.current().requireStore(request.getStoreId());
        return ok(inventoryService.reserve(request, username));
    }

    @PostMapping("/orders/{orderNo}/commit")
    public ResponseEntity<RestAPIResponse> commit(
            @PathVariable String orderNo,
            @RequestHeader(value = "X-Username", required = false) String username) {
        inventoryService.commit(orderNo, username);
        return ok(null);
    }

    @PostMapping("/orders/{orderNo}/release")
    public ResponseEntity<RestAPIResponse> release(
            @PathVariable String orderNo,
            @RequestParam(value = "batchNo", required = false) Integer batchNo,
            @RequestHeader(value = "X-Username", required = false) String username) {
        inventoryService.release(orderNo, batchNo, username);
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
