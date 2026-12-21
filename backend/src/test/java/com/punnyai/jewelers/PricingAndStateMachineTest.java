package com.punnyai.jewelers;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.service.OrderStateMachine;
import com.punnyai.jewelers.service.PricingService;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class PricingAndStateMachineTest {

    @Test
    void calculatesDynamicSilverPriceFormulaAccurately() {
        PricingService service = new PricingService(null);
        Purity p925 = Purity.builder().code("925").label("925 Sterling").fineness(925).build();
        Product product = Product.builder()
                .purity(p925)
                .netWeightGrams(new BigDecimal("10.000"))
                .makingChargeType(Product.ChargeType.PER_GRAM)
                .makingChargeValue(new BigDecimal("50.00"))
                .wastagePercent(new BigDecimal("5.00"))
                .otherCharges(new BigDecimal("100.00"))
                .marginPercent(new BigDecimal("10.00"))
                .taxPercent(new BigDecimal("3.00"))
                .wholesaleMakingChargeType(Product.ChargeType.PER_GRAM)
                .wholesaleMakingChargeValue(new BigDecimal("30.00"))
                .wholesaleWastagePercent(new BigDecimal("2.00"))
                .wholesaleOtherCharges(new BigDecimal("50.00"))
                .wholesaleMarginPercent(new BigDecimal("5.00"))
                .onSale(false)
                .build();
        SilverRate rate = SilverRate.builder().ratePerGram999(new BigDecimal("100.0000")).build();

        PricingService.PriceBreakdown retail = service.calculate(product, null, false, null, rate);
        // metalCost = 10 * (925/1000) * 100 = 925.00
        assertEquals(0, new BigDecimal("925.00").compareTo(retail.getMetalCost()));
        // making = 10 * 50 = 500.00
        assertEquals(0, new BigDecimal("500.00").compareTo(retail.getMakingCharge()));
        // wastage = 5% of 925 = 46.25
        assertEquals(0, new BigDecimal("46.25").compareTo(retail.getWastageCharge()));
        // base = 925 + 500 + 46.25 + 100 = 1571.25; margin 10% = 157.13; taxable = 1728.38
        assertEquals(0, new BigDecimal("1728.38").compareTo(retail.getTaxableAmount()));
        // tax 3% = 51.85; final = 1780.23
        assertEquals(0, new BigDecimal("1780.23").compareTo(retail.getFinalPrice()));

        WholesaleProfile wsp = WholesaleProfile.builder().status(WholesaleProfile.Status.APPROVED).discountPercent(new BigDecimal("5.00")).build();
        PricingService.PriceBreakdown ws = service.calculate(product, null, true, wsp, rate);
        assertTrue(ws.getFinalPrice().compareTo(retail.getFinalPrice()) < 0);
    }

    @Test
    void enforcesValidOrderTransitions() {
        assertDoesNotThrow(() -> OrderStateMachine.assertCanTransition(Order.Status.PENDING_PAYMENT, Order.Status.CONFIRMED));
        assertDoesNotThrow(() -> OrderStateMachine.assertCanTransition(Order.Status.CONFIRMED, Order.Status.PROCESSING));
        assertDoesNotThrow(() -> OrderStateMachine.assertCanTransition(Order.Status.PACKED, Order.Status.SHIPPED));
        assertDoesNotThrow(() -> OrderStateMachine.assertCanTransition(Order.Status.SHIPPED, Order.Status.RTO_INITIATED));

        // Illegal jumps must be rejected
        assertThrows(ApiException.class, () -> OrderStateMachine.assertCanTransition(Order.Status.PENDING_PAYMENT, Order.Status.DELIVERED));
        assertThrows(ApiException.class, () -> OrderStateMachine.assertCanTransition(Order.Status.REFUNDED, Order.Status.CONFIRMED));
    }
}
