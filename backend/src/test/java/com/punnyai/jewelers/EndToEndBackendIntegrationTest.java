package com.punnyai.jewelers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.punnyai.jewelers.common.CryptoUtil;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import com.punnyai.jewelers.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class EndToEndBackendIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper mapper;
    @Autowired UserRepository userRepo;
    @Autowired CategoryRepository catRepo;
    @Autowired PurityRepository purityRepo;
    @Autowired SilverRateRepository rateRepo;
    @Autowired ProductRepository prodRepo;
    @Autowired InventoryItemRepository invRepo;
    @Autowired CouponRepository couponRepo;
    @Autowired OrderRepository orderRepo;
    @Autowired PaymentRepository payRepo;
    @Autowired PasswordEncoder passwordEncoder;
    @Autowired RazorpayService razorpayService;
    @Autowired ShiprocketService shiprocketService;
    @Autowired InventoryService inventoryService;

    private Product seedTestProduct(int stock) {
        Category c = catRepo.save(Category.builder().name("Chains").slug("chains-t-" + System.nanoTime()).active(true).build());
        Purity p = purityRepo.save(Purity.builder().code("925T" + System.nanoTime()).label("925 Sterling").fineness(925).active(true).build());
        if (rateRepo.findFirstByActiveTrueOrderByEffectiveFromDescIdDesc().isEmpty()) {
            rateRepo.save(SilverRate.builder().ratePerGram999(new BigDecimal("100.0000")).source("MANUAL").active(true).effectiveFrom(Instant.now()).build());
        }
        Product prod = prodRepo.save(Product.builder()
                .sku("TSKU-" + System.nanoTime()).name("Test Chain").slug("test-chain-" + System.nanoTime())
                .category(c).purity(p).hallmark("Explicit Test Hallmark")
                .netWeightGrams(new BigDecimal("20.000"))
                .makingChargeType(Product.ChargeType.PER_GRAM).makingChargeValue(new BigDecimal("50.00"))
                .taxPercent(new BigDecimal("3.00")).status(Product.Status.ACTIVE).wholesaleMoq(5).build());
        invRepo.save(InventoryItem.builder().product(prod).finishedQty(stock).reservedQty(0).build());
        return prod;
    }

    @Test
    void rbacBlocksCustomerFromAdminEndpoints() throws Exception {
        String reg = mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("fullName", "Asha", "email", "asha@test.local", "password", "StrongPass123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(reg).get("accessToken").asText();

        mvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void checkoutPriceSnapshotPersistsAfterSilverRateChange_AndShipmentDoesNotMarkShipped() throws Exception {
        Product prod = seedTestProduct(5);
        couponRepo.save(Coupon.builder().code("TEST10").discountType(Coupon.DiscountType.PERCENT)
                .discountValue(new BigDecimal("10.00")).minOrderAmount(BigDecimal.ZERO).active(true).build());

        // Register & login customer
        String reg = mvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("fullName", "Priya", "email", "priya@test.local", "password", "StrongPass123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String token = mapper.readTree(reg).get("accessToken").asText();

        // Add to cart
        mvc.perform(post("/api/v1/cart/items").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("productId", prod.getId(), "quantity", 1))))
                .andExpect(status().isOk());

        // Apply coupon & checkout
        String co = mvc.perform(post("/api/v1/orders/checkout").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of(
                                "recipientName", "Priya", "phone", "9876543210",
                                "line1", "12 MG Road", "city", "Pune", "state", "Maharashtra", "pincode", "411001",
                                "paymentMethod", "RAZORPAY", "couponCode", "TEST10"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        var root = mapper.readTree(co);
        String orderNumber = root.get("order").get("orderNumber").asText();
        Long orderId = root.get("order").get("id").asLong();
        String totalBefore = root.get("order").get("totalAmount").asText();
        String provOrderId = root.get("payment").get("providerOrderId").asText();
        assertEquals("SIMULATED", root.get("payment").get("mode").asText());

        // Verify SIMULATED payment
        mvc.perform(post("/api/v1/payments/razorpay/verify").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(Map.of("providerOrderId", provOrderId, "simulateSuccess", true))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.order.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.order.paymentStatus").value("SIMULATED_PAID"));

        // Change silver rate dramatically -> old order MUST remain unchanged!
        rateRepo.findAll().forEach(r -> { r.setActive(false); rateRepo.save(r); });
        rateRepo.save(SilverRate.builder().ratePerGram999(new BigDecimal("250.0000")).source("MANUAL").active(true).effectiveFrom(Instant.now()).build());
        Order persisted = orderRepo.findByOrderNumber(orderNumber).orElseThrow();
        assertEquals(0, new BigDecimal(totalBefore).compareTo(persisted.getTotalAmount()));
        assertEquals(0, new BigDecimal("100.0000").compareTo(persisted.getSilverRate999Snapshot()));

        // Create SIMULATED shipment -> Order MUST NOT be marked SHIPPED!
        User admin = userRepo.save(User.builder().fullName("Admin").email("admin-t@test.local")
                .passwordHash(passwordEncoder.encode("AdminPass123!")).role(User.Role.ADMIN).active(true).build());
        Shipment s = shiprocketService.createShipment(orderId, null, null, new BigDecimal("0.30"), admin);
        assertEquals(Shipment.Mode.SIMULATED, s.getMode());
        assertEquals(Order.Status.CONFIRMED, orderRepo.findById(orderId).orElseThrow().getStatus());

        // Refund partial amount in SIMULATED mode
        Refund rf = razorpayService.createRefund(orderId, new BigDecimal("100.00"), "Test partial", admin);
        assertEquals(Refund.Status.SIMULATED_PROCESSED, rf.getStatus());
        assertEquals(Order.Status.PARTIALLY_REFUNDED, orderRepo.findById(orderId).orElseThrow().getStatus());
    }

    @Test
    void razorpayWebhookVerifiesRawBodyHmacAndDeduplicates() throws Exception {
        String payload = "{\"event\":\"payment.captured\",\"payload\":{\"payment\":{\"entity\":{\"id\":\"pay_1\",\"order_id\":\"ord_none\"}}}}";
        String badSig = "deadbeef";
        // Invalid signature rejected
        mvc.perform(post("/api/v1/webhooks/razorpay")
                        .header("X-Razorpay-Signature", badSig)
                        .header("X-Razorpay-Event-Id", "evt_bad_1")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isUnauthorized());

        String goodSig = CryptoUtil.hmacSha256Hex("test_webhook_secret_key", payload);
        mvc.perform(post("/api/v1/webhooks/razorpay")
                        .header("X-Razorpay-Signature", goodSig)
                        .header("X-Razorpay-Event-Id", "evt_ok_1")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("processed"));

        // Duplicate ignored
        mvc.perform(post("/api/v1/webhooks/razorpay")
                        .header("X-Razorpay-Signature", goodSig)
                        .header("X-Razorpay-Event-Id", "evt_ok_1")
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("duplicate_ignored"));
    }

    @Test
    void preventsOversellingAndHandlesReservation() {
        Product prod = seedTestProduct(1);
        User u = userRepo.save(User.builder().fullName("U").email("u-ov@test.local")
                .passwordHash(passwordEncoder.encode("Pass12345!")).role(User.Role.CUSTOMER).active(true).build());
        Order o1 = orderRepo.save(Order.builder().orderNumber("PJ-OV-1").user(u).silverRate999Snapshot(BigDecimal.TEN)
                .subtotalAmount(BigDecimal.TEN).taxableAmount(BigDecimal.TEN).taxAmount(BigDecimal.ZERO).totalAmount(BigDecimal.TEN)
                .shippingName("A").shippingPhone("1").shippingLine1("L").shippingCity("C").shippingState("S").shippingPincode("400001").build());

        inventoryService.reserveForOrder(o1, prod, null, 1, Instant.now().plusSeconds(600), u);
        // Second reservation of 1 when only 1 existed must throw conflict
        assertThrows(Exception.class, () ->
                inventoryService.reserveForOrder(o1, prod, null, 1, Instant.now().plusSeconds(600), u));
    }
}
