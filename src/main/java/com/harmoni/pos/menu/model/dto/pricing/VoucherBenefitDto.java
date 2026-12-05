package com.harmoni.pos.menu.model.dto.pricing;

import com.harmoni.pos.menu.model.DiscountType;
import lombok.Data;

import java.math.BigDecimal;

/**
 * A customer loyalty voucher that the order service has already validated and
 * reserved with the customer service.
 * <p>
 * It is applied after the catalog promotion engine, on the post-promotion net, so
 * the voucher cannot be combined into a catalog promotion or bypass its caps.
 */
@Data
public class VoucherBenefitDto {

    private String code;

    private String name;

    private DiscountType discountType;

    private BigDecimal discountValue;

    private String claimId;
}
