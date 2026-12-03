package com.harmoni.pos.http.controller.customization;

import com.harmoni.pos.business.service.customization.CustomizationService;
import com.harmoni.pos.component.CallerScopeContext;
import com.harmoni.pos.menu.model.dto.CustomizationDto;
import com.harmoni.pos.http.response.RestAPIResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for managing Customization entities.
 */
@RestController
@RequestMapping("/api/v1/customization")
@RequiredArgsConstructor
@Slf4j
@PreAuthorize("hasAnyAuthority('menu:view', 'menu:edit', 'catalog:read', 'catalog:write', 'rbac:manage')")
public class CustomizationController {

    private final CustomizationService customizationService;

    /**
     * Creates a new customization.
     *
     * @param customizationDto the customization DTO
     * @return ResponseEntity with creation result
     */
    @PostMapping("")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:write', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> create(@RequestHeader("X-Username") String username, @Valid @RequestBody CustomizationDto customizationDto) {
        if (customizationDto.getBrandId() != null) {
            CallerScopeContext.current().requireBrand(customizationDto.getBrandId());
        }
        int id = customizationService.createCustomization(username, customizationDto.toEntity());
        log.debug("Customization created with ID: {}", id);
        return new ResponseEntity<>(RestAPIResponse.builder().httpStatus(HttpStatus.CREATED.value()).build(), HttpStatus.CREATED);
    }

    /**
     * Retrieves a paginated list of customizations.
     *
     * @param username  the username
     * @param brandId    optional brand scope; defaults to the caller's store brand
     * @param search     optional name filter
     * @param page       the page number
     * @param size       the page size
     * @return ResponseEntity with paginated list
     */
    @GetMapping("")
    public ResponseEntity<RestAPIResponse> list(@RequestHeader("X-Username") String username,
                                                @RequestParam(name = "brandId", required = false) Integer brandId,
                                                @RequestParam(name = "search", required = false, defaultValue = "") String search,
                                                @RequestParam(name = "page") int page,
                                                @RequestParam(name = "size") int size) {
        if (brandId != null) {
            CallerScopeContext.current().requireBrand(brandId);
        }
        return new ResponseEntity<>(
                RestAPIResponse.builder()
                        .httpStatus(HttpStatus.OK.value())
                        .data(customizationService.listPaginated(username, brandId, page, size, search))
                        .build(),
                HttpStatus.OK
        );
    }

    /**
     * Retrieves a customization by its ID.
     *
     * @param id the customization ID
     * @return ResponseEntity with customization details
     */
    @GetMapping("/{id}")
    public ResponseEntity<RestAPIResponse> get(@PathVariable Integer id) {
        return new ResponseEntity<>(
                RestAPIResponse.builder()
                        .httpStatus(HttpStatus.OK.value())
                        .data(customizationService.getCustomizationByIdScoped(id, CallerScopeContext.current()))
                        .build(),
                HttpStatus.OK
        );
    }

    /**
     * Updates an existing customization, including its options and tier-based prices.
     *
     * @param id the customization ID
     * @param customizationDto the customization DTO
     * @return ResponseEntity with update result
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:write', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> update(@PathVariable Integer id,
                                                  @Valid @RequestBody CustomizationDto customizationDto) {
        customizationService.getCustomizationByIdScoped(id, CallerScopeContext.current());
        customizationDto.setId(id);
        int rows = customizationService.updateCustomization(customizationDto.toEntity());
        log.debug("Customization updated with ID: {}, rows: {}", id, rows);
        return new ResponseEntity<>(RestAPIResponse.builder().httpStatus(HttpStatus.OK.value()).build(), HttpStatus.OK);
    }

    /**
     * Deletes a customization by its ID.
     *
     * @param id the customization ID
     * @return ResponseEntity with deletion status
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> delete(@PathVariable Integer id) {
        customizationService.getCustomizationByIdScoped(id, CallerScopeContext.current());
        int rows = customizationService.deleteCustomization(id);
        log.debug("Customization deleted with ID: {}, rows: {}", id, rows);
        return new ResponseEntity<>(
                RestAPIResponse.builder()
                        .httpStatus(HttpStatus.OK.value())
                        .build(),
                HttpStatus.OK
        );
    }

    /**
     * Retrieves all customizations for a specific product ID.
     *
     * @param productId the product ID
     * @return ResponseEntity with product's customizations
     */
    @GetMapping("/product/{productId}")
    public ResponseEntity<RestAPIResponse> getByProductId(@PathVariable Integer productId) {
        return new ResponseEntity<>(
                RestAPIResponse.builder()
                        .httpStatus(HttpStatus.OK.value())
                        .data(customizationService.getCustomizationByIdScoped(productId, CallerScopeContext.current()))
                        .build(),
                HttpStatus.OK
        );
    }
}
