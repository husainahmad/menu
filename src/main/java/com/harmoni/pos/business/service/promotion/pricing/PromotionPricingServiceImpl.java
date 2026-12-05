package com.harmoni.pos.business.service.promotion.pricing;

import com.harmoni.pos.business.service.promotion.engine.AppliedDiscount;
import com.harmoni.pos.business.service.promotion.engine.CartLine;
import com.harmoni.pos.business.service.promotion.engine.DiscountOutcome;
import com.harmoni.pos.business.service.promotion.engine.PromotionContext;
import com.harmoni.pos.business.service.promotion.engine.PromotionEngine;
import com.harmoni.pos.business.service.promotion.engine.TargetMatch;
import com.harmoni.pos.exception.BusinessBadRequestException;
import com.harmoni.pos.menu.model.dto.pricing.CartLineDto;
import com.harmoni.pos.menu.model.dto.pricing.PricedLineDto;
import com.harmoni.pos.menu.model.dto.pricing.PromotionPriceRequestDto;
import com.harmoni.pos.menu.model.dto.pricing.PromotionPriceResponseDto;
import com.harmoni.pos.menu.model.dto.pricing.VoucherBenefitDto;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.ObjectUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import java.util.ArrayList;
import java.math.RoundingMode;

/**
 * Translates a priced-basket request into engine types and the engine's answer back
 * into a priced-basket response.
 *
 * @author husainahmad
 */
@RequiredArgsConstructor
@Service("promotionPricingService")
@Slf4j
public class PromotionPricingServiceImpl implements PromotionPricingService {

    private final PromotionEngine promotionEngine;

    /**
     * {@inheritDoc}
     *
     * <p>The response is assembled by position rather than by looking the outcomes up,
     * so a caller always gets one entry per requested line in the order it asked for,
     * even if the engine were ever to change the order it returns them in.</p>
     */
    @Override
    public PromotionPriceResponseDto price(PromotionPriceRequestDto request) {
        if (request == null || ObjectUtils.isEmpty(request.getLines())) {
            throw new BusinessBadRequestException("exception.promotionPrice.emptyRequest", null);
        }
        PromotionContext context = toContext(request);
        List<CartLineDto> requested = request.getLines();

        List<CartLine> lines = new ArrayList<>(requested.size());
        for (CartLineDto line : requested) {
            lines.add(line.toCartLine());
        }

        List<DiscountOutcome> outcomes = promotionEngine.evaluate(lines, context);
        if (request.getBenefit() != null) {
            outcomes = applyVoucher(outcomes, request.getBenefit());
        }

        List<PricedLineDto> priced = new ArrayList<>(requested.size());
        BigDecimal totalDiscount = BigDecimal.ZERO;
        BigDecimal totalNet = BigDecimal.ZERO;
        for (int i = 0; i < requested.size(); i++) {
            PricedLineDto pricedLine = PricedLineDto.of(i, outcomes.get(i));
            priced.add(pricedLine);
            totalDiscount = totalDiscount.add(pricedLine.getDiscountAmount());
            totalNet = totalNet.add(pricedLine.getNetAmount());
        }
        log.debug("Priced {} line(s), discounting {}", priced.size(), totalDiscount);

        PromotionPriceResponseDto response = new PromotionPriceResponseDto();
        response.setLines(priced);
        response.setTotalDiscount(totalDiscount);
        response.setTotalNet(totalNet);
        return response;
    }

    /**
     * Applies a validated customer voucher to the post-promotion net.
     * <p>
     * The voucher is allocated proportionally across the surviving line nets, so
     * the order audit can record it against the same lines as the catalog
     * discounts. Percentage vouchers are a percentage of the net; fixed vouchers
     * are capped at the net.
     *
     * @param outcomes the catalog promotion outcomes
     * @param benefit  the validated voucher
     * @return outcomes with the voucher discount appended per line
     */
    private static List<DiscountOutcome> applyVoucher(List<DiscountOutcome> outcomes,
                                                      VoucherBenefitDto benefit) {
        BigDecimal netTotal = outcomes.stream()
                .map(DiscountOutcome::netAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal value = benefit.getDiscountValue() == null ? BigDecimal.ZERO : benefit.getDiscountValue();
        if (netTotal.signum() <= 0 || value.signum() <= 0 || benefit.getDiscountType() == null) {
            return outcomes;
        }
        BigDecimal amount = switch (benefit.getDiscountType()) {
            case PERCENTAGE -> netTotal.multiply(value)
                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
            case FIXED_AMOUNT -> value.min(netTotal).setScale(2, RoundingMode.HALF_UP);
            default -> BigDecimal.ZERO;
        };
        if (amount.signum() <= 0) {
            return outcomes;
        }
        List<BigDecimal> shares = proportionalShares(outcomes, amount, netTotal);
        List<DiscountOutcome> enriched = new ArrayList<>(outcomes.size());
        for (int i = 0; i < outcomes.size(); i++) {
            DiscountOutcome outcome = outcomes.get(i);
            BigDecimal share = shares.get(i);
            if (share.signum() <= 0) {
                enriched.add(outcome);
                continue;
            }
            List<AppliedDiscount> discounts = new ArrayList<>(outcome.discounts());
            discounts.add(new AppliedDiscount(outcome.orderItemId(), null,
                    benefit.getCode(), benefit.getName(), com.harmoni.pos.menu.model.DiscountType.VOUCHER,
                    value, share, TargetMatch.NONE));
            enriched.add(new DiscountOutcome(outcome.orderItemId(), outcome.grossAmount(), discounts));
        }
        return enriched;
    }

    private static List<BigDecimal> proportionalShares(List<DiscountOutcome> outcomes,
                                                       BigDecimal amount, BigDecimal netTotal) {
        List<BigDecimal> shares = new ArrayList<>(outcomes.size());
        BigDecimal allocated = BigDecimal.ZERO;
        for (DiscountOutcome outcome : outcomes) {
            BigDecimal share = outcome.netAmount()
                    .multiply(amount)
                    .divide(netTotal, 2, RoundingMode.DOWN);
            shares.add(share);
            allocated = allocated.add(share);
        }
        BigDecimal residue = amount.subtract(allocated);
        BigDecimal penny = new BigDecimal("0.01");
        int pennies = residue.divide(penny, 0, RoundingMode.DOWN).intValue();
        if (pennies > 0) {
            List<Integer> order = new ArrayList<>();
            for (int i = 0; i < outcomes.size(); i++) {
                if (outcomes.get(i).netAmount().signum() > 0) {
                    order.add(i);
                }
            }
            order.sort(Comparator.comparing((Integer i) -> outcomes.get(i).netAmount()).reversed());
            for (int i = 0; i < pennies && i < order.size(); i++) {
                int index = order.get(i);
                shares.set(index, shares.get(index).add(penny));
            }
        }
        return shares;
    }

    private static PromotionContext toContext(PromotionPriceRequestDto request) {
        if (request.getContext() == null) {
            throw new BusinessBadRequestException("exception.promotionPrice.contextRequired", null);
        }
        return request.getContext().toPromotionContext();
    }
}
