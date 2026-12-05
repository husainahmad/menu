package com.harmoni.pos.http.controller.promotion;

import com.harmoni.pos.business.service.promotion.PromotionService;
import com.harmoni.pos.business.service.promotion.pricing.PromotionPricingService;
import com.harmoni.pos.component.CallerScope;
import com.harmoni.pos.component.CallerScopeContext;
import com.harmoni.pos.exception.ScopeAccessDeniedException;
import com.harmoni.pos.http.response.RestAPIResponse;
import com.harmoni.pos.menu.model.Promotion;
import com.harmoni.pos.menu.model.PromotionStatus;
import com.harmoni.pos.menu.model.PromotionType;
import com.harmoni.pos.menu.model.dto.add.PromotionAddDto;
import com.harmoni.pos.menu.model.dto.edit.PromotionEditDto;
import com.harmoni.pos.menu.model.dto.pricing.PromotionPriceRequestDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for managing Promotion entities.
 */
@RequiredArgsConstructor
@RestController
@RequestMapping("/api/v1/promotion")
@Slf4j
@PreAuthorize("hasAnyAuthority('menu:view', 'menu:edit', 'catalog:read', 'catalog:write', 'rbac:manage')")
public class PromotionController {

    private final PromotionService promotionService;
    private final PromotionPricingService promotionPricingService;

    /**
     * Creates a promotion along with its schedules, targets, rules and special prices.
     *
     * @param promotionAddDto the aggregate to create
     * @return the created promotion
     */
    @PostMapping("")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:write', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> create(@Valid @RequestBody PromotionAddDto promotionAddDto) {
        CallerScopeContext.current().requireBrand(promotionAddDto.getBrandId());
        Promotion promotion = promotionService.create(promotionAddDto);
        log.debug("Promotion created {} ", promotion.getId());
        return new ResponseEntity<>(RestAPIResponse.builder()
                .httpStatus(HttpStatus.CREATED.value())
                .data(promotion)
                .build(), HttpStatus.CREATED);
    }

    /**
     * Retrieves a paginated, optionally filtered list of promotions.
     *
     * @param status        optional lifecycle state filter
     * @param promotionType optional mechanism filter
     * @param search        optional keyword matched against code and name
     * @param page          the 1-based page number
     * @param size          the page size
     * @return a page of promotions
     */
    @GetMapping("")
    public ResponseEntity<RestAPIResponse> list(@RequestParam(name = "status", required = false) PromotionStatus status,
                                                @RequestParam(name = "promotionType", required = false) PromotionType promotionType,
                                                @RequestParam(name = "search", required = false) String search,
                                                @RequestParam(name = "brandId", required = false) Integer brandId,
                                                @RequestParam(name = "page") int page,
                                                @RequestParam(name = "size") int size) {
        CallerScope scope = CallerScopeContext.current();
        if (brandId != null) {
            CallerScopeContext.current().requireBrand(brandId);
        } else if (!scope.isGlobal()) {
            if (scope.getBrandIds().size() == 1) {
                brandId = scope.getBrandIds().iterator().next();
            } else {
                throw new ScopeAccessDeniedException("A brand id is required for a multi-brand scope");
            }
        }
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionService.listPaginated(status, promotionType, search, brandId, page, size))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves a promotion with all child collections populated.
     *
     * @param id the promotion ID
     * @return the promotion
     */
    @GetMapping("/{id:\\d+}")
    public ResponseEntity<RestAPIResponse> get(@PathVariable("id") Long id) {
        Promotion promotion = promotionService.getScoped(id, CallerScopeContext.current());
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotion)
                .error(null)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves a promotion by its unique code, without child collections.
     *
     * @param code the promotion code
     * @return the promotion
     */
    @GetMapping("/code/{code}")
    public ResponseEntity<RestAPIResponse> getByCode(@PathVariable("code") String code) {
        Promotion promotion = promotionService.getByCodeScoped(code, CallerScopeContext.current());
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotion)
                .error(null)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Finds active promotions targeting a product, sku or category.
     * GET /api/v1/promotion/for-catalog-item?productId=&skuId=&categoryId=
     */
    @GetMapping("/for-catalog-item")
    @PreAuthorize("hasAnyAuthority('catalog:read', 'menu:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> listForCatalogItem(
            @RequestParam(name = "productId", required = false) Long productId,
            @RequestParam(name = "skuId", required = false) Long skuId,
            @RequestParam(name = "categoryId", required = false) Long categoryId) {
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionService.listForCatalogItem(
                        productId, skuId, categoryId, CallerScopeContext.current()))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Retrieves the promotions that may be redeemed right now.
     *
     * @return list of promotions ordered by priority
     */
    @GetMapping("/redeemable")
    public ResponseEntity<RestAPIResponse> listRedeemable() {
        CallerScope scope = CallerScopeContext.current();
        List<Promotion> promotions = promotionService.listRedeemable().stream()
                .filter(promotion -> scope.canAccessBrand(promotion.getBrandId()))
                .toList();
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotions)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Updates a promotion. An omitted child collection is left untouched, an empty
     * one is cleared.
     *
     * @param promotionEditDto the aggregate to update
     * @return the updated promotion
     */
    @PutMapping("")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:write', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> put(@Valid @RequestBody PromotionEditDto promotionEditDto) {
        promotionService.getScoped(promotionEditDto.getId(), CallerScopeContext.current());
        CallerScopeContext.current().requireBrand(promotionEditDto.getBrandId());
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionService.update(promotionEditDto))
                .error(null)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Moves a promotion to a new lifecycle state without touching its configuration.
     *
     * @param id     the promotion ID
     * @param status the new lifecycle state
     * @return the number of updated rows
     */
    @PatchMapping("/{id:\\d+}/status")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:write', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> patchStatus(@PathVariable("id") Long id,
                                                       @RequestParam("status") PromotionStatus status) {
        promotionService.getScoped(id, CallerScopeContext.current());
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionService.updateStatus(id, status))
                .error(null)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Prices a basket of sale lines against the live promotion catalogue.
     * <p>
     * This is what an order service calls when a customer confirms a basket. It is a
     * pure price request: nothing is persisted, and the request cannot influence what
     * the promotions are worth. The caller supplies only what it is selling.
     *
     * @param request the cart lines and the store, chain and zone the sale is in
     * @return one priced line per requested line, plus the order wide saving
     */
    @PostMapping("/price")
    @PreAuthorize("hasAnyAuthority('menu:view', 'catalog:read', 'order:view', 'terminal:view', 'availability:view', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> price(@Valid @RequestBody PromotionPriceRequestDto request) {
        // A POS client must never be able to inject a customer voucher benefit.
        request.setBenefit(null);
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionPricingService.price(request))
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Deletes a promotion and its child collections.
     *
     * @param id the promotion ID
     * @return the number of deleted rows
     */
    @DeleteMapping("/{id:\\d+}")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> delete(@PathVariable("id") Long id) {
        promotionService.getScoped(id, CallerScopeContext.current());
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionService.delete(id))
                .error(null)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

    /**
     * Deletes every promotion matching the given filter.
     *
     * @param status        optional lifecycle state filter
     * @param promotionType optional mechanism filter
     * @param search        optional keyword matched against code and name
     * @return the number of deleted rows
     */
    @DeleteMapping("")
    @PreAuthorize("hasAnyAuthority('menu:edit', 'catalog:delete', 'rbac:manage')")
    public ResponseEntity<RestAPIResponse> deleteByFilter(@RequestParam(name = "status", required = false) PromotionStatus status,
                                                          @RequestParam(name = "promotionType", required = false) PromotionType promotionType,
                                                          @RequestParam(name = "search", required = false) String search,
                                                          @RequestParam(name = "brandId", required = false) Integer brandId) {
        CallerScope scope = CallerScopeContext.current();
        if (brandId != null) {
            CallerScopeContext.current().requireBrand(brandId);
        } else if (!scope.isGlobal()) {
            throw new ScopeAccessDeniedException("A brand id is required to delete promotions within a scope");
        }
        RestAPIResponse restAPIResponse = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionService.deleteByFilter(status, promotionType, search, brandId))
                .error(null)
                .build();
        return new ResponseEntity<>(restAPIResponse, HttpStatus.OK);
    }

}
