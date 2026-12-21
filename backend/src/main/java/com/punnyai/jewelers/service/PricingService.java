package com.punnyai.jewelers.service;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.entity.Product;
import com.punnyai.jewelers.entity.ProductVariant;
import com.punnyai.jewelers.entity.SilverRate;
import com.punnyai.jewelers.entity.WholesaleProfile;
import com.punnyai.jewelers.repository.SilverRateRepository;
import lombok.Builder;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class PricingService {
    private final SilverRateRepository silverRateRepository;

    @Data
    @Builder
    public static class PriceBreakdown {
        private boolean wholesale;
        private BigDecimal ratePerGram999;
        private int fineness;
        private String purityLabel;
        private BigDecimal netWeightGrams;
        private BigDecimal metalCost;
        private BigDecimal makingCharge;
        private BigDecimal wastageCharge;
        private BigDecimal otherCharges;
        private BigDecimal marginAmount;
        private BigDecimal variantPriceDelta;
        private BigDecimal saleDiscountAmount;
        private BigDecimal wholesaleTierDiscountAmount;
        private BigDecimal taxableAmount;
        private BigDecimal taxPercent;
        private BigDecimal taxAmount;
        private BigDecimal finalPrice;
        private BigDecimal retailFinalPrice;
        private boolean rateAvailable;
    }

    public SilverRate getCurrentRateOrNull() {
        return silverRateRepository.findFirstByActiveTrueOrderByEffectiveFromDescIdDesc().orElse(null);
    }

    public SilverRate requireCurrentRate() {
        SilverRate rate = getCurrentRateOrNull();
        if (rate == null) {
            throw ApiException.conflict("No active silver rate is configured. Please ask an admin to set the 999 silver rate per gram.");
        }
        return rate;
    }

    public PriceBreakdown calculate(Product product, ProductVariant variant, boolean isWholesale,
                                    WholesaleProfile wsProfile, SilverRate rate) {
        if (rate == null) {
            return PriceBreakdown.builder()
                    .wholesale(isWholesale)
                    .fineness(product.getPurity().getFineness())
                    .purityLabel(product.getPurity().getLabel())
                    .netWeightGrams(product.getNetWeightGrams())
                    .rateAvailable(false)
                    .metalCost(BigDecimal.ZERO)
                    .makingCharge(BigDecimal.ZERO)
                    .wastageCharge(BigDecimal.ZERO)
                    .otherCharges(BigDecimal.ZERO)
                    .marginAmount(BigDecimal.ZERO)
                    .variantPriceDelta(BigDecimal.ZERO)
                    .saleDiscountAmount(BigDecimal.ZERO)
                    .wholesaleTierDiscountAmount(BigDecimal.ZERO)
                    .taxableAmount(BigDecimal.ZERO)
                    .taxPercent(nz(product.getTaxPercent()))
                    .taxAmount(BigDecimal.ZERO)
                    .finalPrice(BigDecimal.ZERO)
                    .retailFinalPrice(BigDecimal.ZERO)
                    .build();
        }

        PriceBreakdown retail = computeInternal(product, variant, false, null, rate.getRatePerGram999());
        if (!isWholesale) {
            retail.setRetailFinalPrice(retail.getFinalPrice());
            return retail;
        }
        PriceBreakdown ws = computeInternal(product, variant, true, wsProfile, rate.getRatePerGram999());
        ws.setRetailFinalPrice(retail.getFinalPrice());
        return ws;
    }

    private PriceBreakdown computeInternal(Product product, ProductVariant variant, boolean isWholesale,
                                           WholesaleProfile wsProfile, BigDecimal rate999) {
        BigDecimal weight = nz(product.getNetWeightGrams());
        BigDecimal variantDelta = BigDecimal.ZERO;
        if (variant != null) {
            weight = weight.add(nz(variant.getWeightDeltaGrams()));
            variantDelta = nz(variant.getPriceDelta());
        }
        if (weight.compareTo(BigDecimal.ZERO) < 0) weight = BigDecimal.ZERO;

        int fineness = product.getPurity().getFineness();
        BigDecimal finenessFactor = BigDecimal.valueOf(fineness)
                .divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP);

        // Metal cost = net weight × fineness / 1000 × rate per gram of 999 silver
        BigDecimal metalCost = money(weight.multiply(finenessFactor).multiply(rate999));

        Product.ChargeType makingType = isWholesale ? product.getWholesaleMakingChargeType() : product.getMakingChargeType();
        BigDecimal makingVal = isWholesale ? nz(product.getWholesaleMakingChargeValue()) : nz(product.getMakingChargeValue());
        BigDecimal wastagePct = isWholesale ? nz(product.getWholesaleWastagePercent()) : nz(product.getWastagePercent());
        BigDecimal other = isWholesale ? nz(product.getWholesaleOtherCharges()) : nz(product.getOtherCharges());
        BigDecimal marginPct = isWholesale ? nz(product.getWholesaleMarginPercent()) : nz(product.getMarginPercent());

        BigDecimal makingCharge = switch (makingType) {
            case PER_GRAM -> money(weight.multiply(makingVal));
            case FLAT -> money(makingVal);
            case PERCENT -> money(metalCost.multiply(makingVal).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        };

        BigDecimal wastageCharge = money(metalCost.multiply(wastagePct).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        BigDecimal baseCost = metalCost.add(makingCharge).add(wastageCharge).add(money(other)).add(money(variantDelta));
        BigDecimal marginAmount = money(baseCost.multiply(marginPct).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        BigDecimal preDiscount = baseCost.add(marginAmount);

        BigDecimal saleDiscount = BigDecimal.ZERO;
        if (!isWholesale && Boolean.TRUE.equals(product.getOnSale()) && nz(product.getSaleDiscountPercent()).compareTo(BigDecimal.ZERO) > 0) {
            saleDiscount = money(preDiscount.multiply(product.getSaleDiscountPercent())
                    .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        }

        BigDecimal wsDiscount = BigDecimal.ZERO;
        if (isWholesale && wsProfile != null && wsProfile.getStatus() == WholesaleProfile.Status.APPROVED
                && nz(wsProfile.getDiscountPercent()).compareTo(BigDecimal.ZERO) > 0) {
            wsDiscount = money(preDiscount.multiply(wsProfile.getDiscountPercent())
                    .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        }

        BigDecimal taxable = preDiscount.subtract(saleDiscount).subtract(wsDiscount);
        if (taxable.compareTo(BigDecimal.ZERO) < 0) taxable = BigDecimal.ZERO;
        taxable = money(taxable);

        BigDecimal taxPct = nz(product.getTaxPercent());
        BigDecimal taxAmount = money(taxable.multiply(taxPct).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        BigDecimal finalPrice = money(taxable.add(taxAmount));

        return PriceBreakdown.builder()
                .wholesale(isWholesale)
                .ratePerGram999(rate999)
                .fineness(fineness)
                .purityLabel(product.getPurity().getLabel())
                .netWeightGrams(weight)
                .metalCost(metalCost)
                .makingCharge(makingCharge)
                .wastageCharge(wastageCharge)
                .otherCharges(money(other))
                .marginAmount(marginAmount)
                .variantPriceDelta(money(variantDelta))
                .saleDiscountAmount(saleDiscount)
                .wholesaleTierDiscountAmount(wsDiscount)
                .taxableAmount(taxable)
                .taxPercent(taxPct)
                .taxAmount(taxAmount)
                .finalPrice(finalPrice)
                .rateAvailable(true)
                .build();
    }

    public static BigDecimal money(BigDecimal val) {
        return nz(val).setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal nz(BigDecimal val) {
        return val == null ? BigDecimal.ZERO : val;
    }
}
