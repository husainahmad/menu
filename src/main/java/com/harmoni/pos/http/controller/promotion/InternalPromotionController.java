package com.harmoni.pos.http.controller.promotion;

import com.harmoni.pos.business.service.promotion.pricing.PromotionPricingService;
import com.harmoni.pos.http.response.RestAPIResponse;
import com.harmoni.pos.menu.model.dto.pricing.PromotionPriceRequestDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal pricing entry point used by the order service. Unlike the public
 * endpoint it accepts a customer loyalty voucher that the order service has
 * already validated and reserved.
 */
@RestController
@RequestMapping("/internal/v1/promotion")
@RequiredArgsConstructor
public class InternalPromotionController {

    private final PromotionPricingService promotionPricingService;

    @PostMapping("/price")
    public ResponseEntity<RestAPIResponse> price(@Valid @RequestBody PromotionPriceRequestDto request) {
        RestAPIResponse response = RestAPIResponse.builder()
                .httpStatus(HttpStatus.OK.value())
                .data(promotionPricingService.price(request))
                .build();
        return new ResponseEntity<>(response, HttpStatus.OK);
    }
}
