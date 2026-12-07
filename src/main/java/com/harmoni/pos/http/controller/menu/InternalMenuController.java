package com.harmoni.pos.http.controller.menu;

import org.springframework.security.access.prepost.PreAuthorize;

import com.harmoni.pos.component.CallerScopeContext;
import com.harmoni.pos.business.service.inventory.InventoryService;
import com.harmoni.pos.business.service.product.ProductService;
import com.harmoni.pos.business.service.validation.OrderItemValidationService;
import com.harmoni.pos.http.response.RestAPIResponse;
import com.harmoni.pos.menu.model.dto.product.ResolveProductsRequest;
import com.harmoni.pos.menu.model.dto.validation.ValidateOrderItemsRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The menu service's answer to the order service's question.
 * <p>
 * These endpoints are for other services, not for the POS client. A client holding a basket
 * across a shift is holding a description of the menu from whenever the basket was started,
 * and nothing in the request can be trusted to still describe what the shop sells. The order
 * service asks here immediately before it creates the order, and the answer it gets back is
 * the catalogue's, not the client's.
 *
 * @author husainahmad
 */
@RestController
@RequestMapping("/internal/v1/menu")
@RequiredArgsConstructor
@Slf4j
public class InternalMenuController {

    private final OrderItemValidationService orderItemValidationService;
    private final InventoryService inventoryService;
    private final ProductService productService;

    /**
     * Validates a list of order items against the current menu and inventory.
     * <p>
     * This endpoint is intended for internal use by other services, not for direct client access.
     * It checks that the requested items are valid and available, and optionally reserves stock.
     *
     * @param username the username of the requesting service (optional)
     * @param request  the request containing order items to validate
     * @return a response entity containing the validation results
     */
    @PostMapping("/validate-order-items")
    @PreAuthorize("hasAnyAuthority('menu:view', 'catalog:read', 'organization:read', 'order:view', 'terminal:view', 'availability:view', 'employee:view', 'user:read', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> validateOrderItems(
            @RequestHeader(value = "X-Username", required = false) String username,
            @Valid @RequestBody ValidateOrderItemsRequest request) {
        var validated = orderItemValidationService.validate(request);
        if (request.isReserveStock()) {
            inventoryService.reserveForValidation(request, username);
        }
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(validated)
                .error(null)
                .build();
        log.debug("Validated {} order items for store {}", request.getItems().size(), request.getStoreId());
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }


    @PostMapping("/products/resolve")
    public ResponseEntity<RestAPIResponse> resolveProducts(
            @Valid @RequestBody ResolveProductsRequest request) {
        CallerScopeContext.current().requireStore(request.getStoreId());
        return new ResponseEntity<>(RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(productService.getForRecommendations(request.getStoreId(), request.getProductIds()))
                .error(null)
                .build(), HttpStatus.OK);
    }

}
