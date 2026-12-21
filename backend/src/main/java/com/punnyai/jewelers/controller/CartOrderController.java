package com.punnyai.jewelers.controller;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import com.punnyai.jewelers.security.UserPrincipal;
import com.punnyai.jewelers.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class CartOrderController {
    private final CartRepository cartRepository;
    private final ProductRepository productRepository;
    private final ProductVariantRepository variantRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final CouponRepository couponRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final AddressRepository addressRepository;
    private final StoreSettingRepository storeSettingRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;
    private final InventoryService inventoryService;
    private final RazorpayService razorpayService;
    private final NotificationService notificationService;
    private final ViewMapper viewMapper;
    private final AppProperties appProperties;

    public record CartItemReq(@NotNull Long productId, Long variantId, @Min(1) int quantity) {}
    public record CouponReq(@NotBlank String code) {}
    public record CheckoutReq(
            Long addressId,
            String recipientName, String phone, String line1, String line2, String city, String state, String pincode,
            @NotBlank String paymentMethod,
            String customerNotes,
            String couponCode
    ) {}
    public record VerifyPaymentReq(@NotBlank String providerOrderId, String providerPaymentId, String signature, Boolean simulateSuccess) {}

    // ---------- AUTHENTICATED CART ----------
    @GetMapping("/cart")
    @Transactional(readOnly = true)
    public Map<String, Object> getMyCart(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElse(null);
        return buildCartDto(cart, user);
    }

    @PostMapping("/cart/items")
    @Transactional
    public Map<String, Object> addMyCartItem(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody CartItemReq req) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElseGet(() -> cartRepository.save(Cart.builder().user(user).build()));
        upsertCartItem(cart, user, req);
        return buildCartDto(cart, user);
    }

    @PutMapping("/cart/items/{itemId}")
    @Transactional
    public Map<String, Object> updateMyCartItem(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long itemId, @RequestBody Map<String, Integer> body) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElseThrow(() -> ApiException.notFound("Cart not found."));
        int qty = body.getOrDefault("quantity", 1);
        cart.getItems().stream().filter(i -> i.getId().equals(itemId)).findFirst().ifPresent(item -> {
            if (qty <= 0) cart.getItems().remove(item);
            else item.setQuantity(qty);
        });
        cartRepository.save(cart);
        return buildCartDto(cart, user);
    }

    @DeleteMapping("/cart/items/{itemId}")
    @Transactional
    public Map<String, Object> removeMyCartItem(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long itemId) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElseThrow(() -> ApiException.notFound("Cart not found."));
        cart.getItems().removeIf(i -> i.getId().equals(itemId));
        cartRepository.save(cart);
        return buildCartDto(cart, user);
    }

    @PostMapping("/cart/coupon")
    @Transactional
    public Map<String, Object> applyCoupon(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody CouponReq req) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElseThrow(() -> ApiException.badRequest("Your cart is empty."));
        Coupon c = validateCoupon(req.code(), cartSubtotal(cart, user), viewMapper.isApprovedWholesale(user));
        cart.setCouponCode(c.getCode());
        cartRepository.save(cart);
        return buildCartDto(cart, user);
    }

    @DeleteMapping("/cart/coupon")
    @Transactional
    public Map<String, Object> removeCoupon(@AuthenticationPrincipal UserPrincipal principal) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElse(null);
        if (cart != null) { cart.setCouponCode(null); cartRepository.save(cart); }
        return buildCartDto(cart, user);
    }

    // ---------- GUEST CART ----------
    @GetMapping("/cart/guest/{sessionToken}")
    @Transactional(readOnly = true)
    public Map<String, Object> getGuestCart(@PathVariable String sessionToken) {
        Cart cart = cartRepository.findBySessionToken(sessionToken).orElse(null);
        return buildCartDto(cart, null);
    }

    @PostMapping("/cart/guest/{sessionToken}/items")
    @Transactional
    public Map<String, Object> addGuestCartItem(@PathVariable String sessionToken, @Valid @RequestBody CartItemReq req) {
        Cart cart = cartRepository.findBySessionToken(sessionToken).orElseGet(() -> cartRepository.save(Cart.builder().sessionToken(sessionToken).build()));
        upsertCartItem(cart, null, req);
        return buildCartDto(cart, null);
    }

    @DeleteMapping("/cart/guest/{sessionToken}/items/{itemId}")
    @Transactional
    public Map<String, Object> removeGuestItem(@PathVariable String sessionToken, @PathVariable Long itemId) {
        Cart cart = cartRepository.findBySessionToken(sessionToken).orElse(null);
        if (cart != null) { cart.getItems().removeIf(i -> i.getId().equals(itemId)); cartRepository.save(cart); }
        return buildCartDto(cart, null);
    }

    @PostMapping("/cart/merge/{sessionToken}")
    @Transactional
    public Map<String, Object> mergeGuestCart(@AuthenticationPrincipal UserPrincipal principal, @PathVariable String sessionToken) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart guest = cartRepository.findBySessionToken(sessionToken).orElse(null);
        Cart mine = cartRepository.findByUserId(user.getId()).orElseGet(() -> cartRepository.save(Cart.builder().user(user).build()));
        if (guest != null && !guest.getItems().isEmpty()) {
            for (CartItem gi : guest.getItems()) {
                upsertCartItem(mine, user, new CartItemReq(gi.getProduct().getId(), gi.getVariant() != null ? gi.getVariant().getId() : null, gi.getQuantity()));
            }
            if (mine.getCouponCode() == null && guest.getCouponCode() != null) {
                mine.setCouponCode(guest.getCouponCode());
            }
            cartRepository.save(mine);
            cartRepository.delete(guest);
        }
        return buildCartDto(mine, user);
    }

    // ---------- CHECKOUT ----------
    @PostMapping("/orders/checkout")
    @Transactional
    public Map<String, Object> checkout(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody CheckoutReq req) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        Cart cart = cartRepository.findByUserId(user.getId()).orElseThrow(() -> ApiException.badRequest("Your cart is empty."));
        if (cart.getItems().isEmpty()) throw ApiException.badRequest("Your cart is empty.");

        SilverRate rate = pricingService.requireCurrentRate();
        boolean isWs = viewMapper.isApprovedWholesale(user);
        WholesaleProfile wsp = isWs ? viewMapper.getApprovedWholesaleProfile(user) : null;

        Order.PaymentMethod payMethod = "COD".equalsIgnoreCase(req.paymentMethod()) ? Order.PaymentMethod.COD : Order.PaymentMethod.RAZORPAY;

        // Resolve shipping address
        String name, phone, line1, line2, city, state, pincode;
        if (req.addressId() != null) {
            Address a = addressRepository.findByIdAndUserId(req.addressId(), user.getId())
                    .orElseThrow(() -> ApiException.notFound("Selected address not found."));
            name = a.getRecipientName(); phone = a.getPhone(); line1 = a.getLine1();
            line2 = a.getLine2(); city = a.getCity(); state = a.getState(); pincode = a.getPincode();
        } else {
            if (blank(req.recipientName()) || blank(req.phone()) || blank(req.line1()) || blank(req.city()) || blank(req.state()) || blank(req.pincode())) {
                throw ApiException.badRequest("Please provide a complete shipping address.");
            }
            name = req.recipientName(); phone = req.phone(); line1 = req.line1();
            line2 = req.line2(); city = req.city(); state = req.state(); pincode = req.pincode();
        }

        // Validate MOQ for wholesale
        BigDecimal subtotalPreTax = BigDecimal.ZERO;
        BigDecimal itemTaxTotal = BigDecimal.ZERO;
        boolean hasDemo = false;

        List<OrderItem> pendingItems = new ArrayList<>();
        for (CartItem ci : cart.getItems()) {
            Product p = ci.getProduct();
            if (p.getStatus() != Product.Status.ACTIVE) {
                throw ApiException.conflict("Product " + p.getName() + " is no longer available.");
            }
            if (Boolean.TRUE.equals(p.getIsDemo())) hasDemo = true;
            if (isWs && ci.getQuantity() < p.getWholesaleMoq()) {
                throw ApiException.badRequest("Wholesale MOQ for " + p.getName() + " is " + p.getWholesaleMoq() + " units.");
            }
            PricingService.PriceBreakdown pb = pricingService.calculate(p, ci.getVariant(), isWs, wsp, rate);
            BigDecimal qty = BigDecimal.valueOf(ci.getQuantity());
            BigDecimal lineTaxable = PricingService.money(pb.getTaxableAmount().multiply(qty));
            BigDecimal lineTax = PricingService.money(pb.getTaxAmount().multiply(qty));
            subtotalPreTax = subtotalPreTax.add(lineTaxable);
            itemTaxTotal = itemTaxTotal.add(lineTax);

            pendingItems.add(OrderItem.builder()
                    .product(p)
                    .variant(ci.getVariant())
                    .skuSnapshot(ci.getVariant() != null ? ci.getVariant().getVariantSku() : p.getSku())
                    .productNameSnapshot(p.getName())
                    .variantLabelSnapshot(ci.getVariant() != null ? ci.getVariant().getLabel() : null)
                    .purityLabelSnapshot(pb.getPurityLabel())
                    .finenessSnapshot(pb.getFineness())
                    .hallmarkSnapshot(p.getHallmark())
                    .huidSnapshot(Boolean.TRUE.equals(p.getHuidVerified()) ? p.getHuid() : null)
                    .netWeightGramsSnapshot(pb.getNetWeightGrams())
                    .rate999Snapshot(rate.getRatePerGram999())
                    .metalCostSnapshot(pb.getMetalCost())
                    .makingChargeSnapshot(pb.getMakingCharge())
                    .wastageChargeSnapshot(pb.getWastageCharge())
                    .otherChargeSnapshot(pb.getOtherCharges())
                    .marginAmountSnapshot(pb.getMarginAmount())
                    .taxPercentSnapshot(pb.getTaxPercent())
                    .unitTaxableSnapshot(pb.getTaxableAmount())
                    .unitTaxSnapshot(pb.getTaxAmount())
                    .unitFinalPriceSnapshot(pb.getFinalPrice())
                    .quantity(ci.getQuantity())
                    .lineTotalSnapshot(PricingService.money(lineTaxable.add(lineTax)))
                    .build());
        }

        // Coupon validation
        String code = (req.couponCode() != null && !req.couponCode().isBlank()) ? req.couponCode().trim() : cart.getCouponCode();
        BigDecimal discount = BigDecimal.ZERO;
        Coupon appliedCoupon = null;
        if (code != null && !code.isBlank()) {
            appliedCoupon = validateCoupon(code, subtotalPreTax, isWs);
            discount = computeDiscount(appliedCoupon, subtotalPreTax);
            appliedCoupon.setUsedCount(appliedCoupon.getUsedCount() + 1);
            couponRepository.save(appliedCoupon);
        }

        BigDecimal taxableAfterDiscount = PricingService.money(subtotalPreTax.subtract(discount).max(BigDecimal.ZERO));
        // Proportionally adjust tax after coupon discount
        BigDecimal taxRatio = subtotalPreTax.compareTo(BigDecimal.ZERO) > 0
                ? taxableAfterDiscount.divide(subtotalPreTax, 6, RoundingMode.HALF_UP) : BigDecimal.ONE;
        BigDecimal taxAmount = PricingService.money(itemTaxTotal.multiply(taxRatio));

        BigDecimal freeThresh = new BigDecimal(setting("shipping.free_threshold", "2999.00"));
        BigDecimal flatFee = new BigDecimal(setting("shipping.flat_fee", "99.00"));
        BigDecimal shipping = (isWs || taxableAfterDiscount.compareTo(freeThresh) >= 0) ? BigDecimal.ZERO : flatFee;
        BigDecimal grandTotal = PricingService.money(taxableAfterDiscount.add(taxAmount).add(shipping));

        String orderNumber = "PJ" + (System.currentTimeMillis() % 100000000L) + (100 + new Random().nextInt(899));
        String invPrefix = setting("invoice.prefix", "PJ-INV");
        Instant reserveUntil = Instant.now().plus(appProperties.getReservationMinutes(), ChronoUnit.MINUTES);

        Order order = orderRepository.save(Order.builder()
                .orderNumber(orderNumber)
                .invoiceNumber(invPrefix + "-" + orderNumber)
                .user(user)
                .orderType(isWs ? Order.OrderType.WHOLESALE : Order.OrderType.RETAIL)
                .paymentMethod(payMethod)
                .status(payMethod == Order.PaymentMethod.COD ? Order.Status.CONFIRMED : Order.Status.PENDING_PAYMENT)
                .paymentStatus(payMethod == Order.PaymentMethod.COD ? Order.PaymentStatus.COD_PENDING : Order.PaymentStatus.PENDING)
                .currency("INR")
                .silverRate999Snapshot(rate.getRatePerGram999())
                .subtotalAmount(PricingService.money(subtotalPreTax))
                .discountAmount(discount)
                .couponCode(appliedCoupon != null ? appliedCoupon.getCode() : null)
                .taxableAmount(taxableAfterDiscount)
                .taxAmount(taxAmount)
                .shippingAmount(shipping)
                .totalAmount(grandTotal)
                .shippingName(name).shippingPhone(phone).shippingLine1(line1).shippingLine2(line2)
                .shippingCity(city).shippingState(state).shippingPincode(pincode)
                .customerNotes(req.customerNotes())
                .isDemo(hasDemo)
                .reservationExpiresAt(payMethod == Order.PaymentMethod.COD ? null : reserveUntil)
                .build());

        for (OrderItem oi : pendingItems) {
            oi.setOrder(order);
            order.getItems().add(oi);
        }
        order = orderRepository.save(order);

        // Atomic stock reservations with pessimistic locks
        for (OrderItem oi : order.getItems()) {
            inventoryService.reserveForOrder(order, oi.getProduct(), oi.getVariant(), oi.getQuantity(),
                    payMethod == Order.PaymentMethod.COD ? Instant.now().plus(1, ChronoUnit.DAYS) : reserveUntil, user);
        }

        if (payMethod == Order.PaymentMethod.COD) {
            inventoryService.consumeReservationsOrRecheck(order, user);
            paymentRepository.save(Payment.builder()
                    .order(order).provider(Payment.Provider.COD).mode(Payment.Mode.LIVE)
                    .amount(order.getTotalAmount()).currency("INR").status(Payment.Status.CREATED).build());
            statusHistoryRepository.save(OrderStatusHistory.builder()
                    .order(order).fromStatus(null).toStatus(Order.Status.CONFIRMED.name())
                    .reason("COD order placed and stock allocated").changedBy(user).build());
            notificationService.notifyAllChannels("ORDER_COD:" + order.getId(), user, "ORDER_CONFIRMED",
                    "COD Order " + order.getOrderNumber() + " confirmed",
                    "Your Cash on Delivery order " + order.getOrderNumber() + " for INR " + order.getTotalAmount() + " has been confirmed.");
        } else {
            statusHistoryRepository.save(OrderStatusHistory.builder()
                    .order(order).fromStatus(null).toStatus(Order.Status.PENDING_PAYMENT.name())
                    .reason("Order created with timed stock reservation until " + reserveUntil).changedBy(user).build());
        }

        // Clear cart
        cart.getItems().clear();
        cart.setCouponCode(null);
        cartRepository.save(cart);

        RazorpayService.PaymentInitResult payInit = payMethod == Order.PaymentMethod.RAZORPAY
                ? razorpayService.createPaymentOrder(order, user) : null;

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("order", viewMapper.toOrderDto(order, false));
        resp.put("payment", payInit);
        return resp;
    }

    @PostMapping("/payments/razorpay/init/{orderNumber}")
    @Transactional
    public RazorpayService.PaymentInitResult initPayment(@AuthenticationPrincipal UserPrincipal principal, @PathVariable String orderNumber) {
        Order order = orderRepository.findByOrderNumber(orderNumber).orElseThrow(() -> ApiException.notFound("Order not found."));
        assertOwnerOrAdmin(order, principal);
        User user = userRepository.findById(principal.getId()).orElseThrow();
        return razorpayService.createPaymentOrder(order, user);
    }

    @PostMapping("/payments/razorpay/verify")
    @Transactional
    public Map<String, Object> verifyPayment(@AuthenticationPrincipal UserPrincipal principal, @Valid @RequestBody VerifyPaymentReq req) {
        User user = userRepository.findById(principal.getId()).orElseThrow();
        boolean simOk = req.simulateSuccess() == null || req.simulateSuccess();
        Order updated = razorpayService.verifyCheckoutSignature(req.providerOrderId(), req.providerPaymentId(), req.signature(), simOk, user);
        return Map.of("order", viewMapper.toOrderDto(updated, false));
    }

    // ---------- CUSTOMER ORDERS & TRACKING ----------
    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> myOrders(@AuthenticationPrincipal UserPrincipal principal) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(principal.getId()).stream()
                .map(o -> viewMapper.toOrderDto(o, false)).toList();
    }

    @GetMapping("/orders/{orderNumber}")
    @Transactional(readOnly = true)
    public Map<String, Object> orderDetail(@AuthenticationPrincipal UserPrincipal principal, @PathVariable String orderNumber) {
        Order order = orderRepository.findByOrderNumber(orderNumber).orElseThrow(() -> ApiException.notFound("Order not found."));
        assertOwnerOrAdmin(order, principal);
        return viewMapper.toOrderDto(order, false);
    }

    @PostMapping("/orders/{orderNumber}/cancel")
    @Transactional
    public Map<String, Object> cancelMyOrder(@AuthenticationPrincipal UserPrincipal principal, @PathVariable String orderNumber,
                                             @RequestBody(required = false) Map<String, String> body) {
        Order order = orderRepository.findByOrderNumber(orderNumber).orElseThrow(() -> ApiException.notFound("Order not found."));
        assertOwnerOrAdmin(order, principal);
        if (!List.of(Order.Status.PENDING_PAYMENT, Order.Status.CONFIRMED, Order.Status.PROCESSING).contains(order.getStatus())) {
            throw ApiException.conflict("Order cannot be cancelled in status " + order.getStatus() + ".");
        }
        Order.Status prev = order.getStatus();
        OrderStateMachine.assertCanTransition(prev, Order.Status.CANCELLED);
        User user = userRepository.findById(principal.getId()).orElseThrow();
        order.setStatus(Order.Status.CANCELLED);
        orderRepository.save(order);
        if (prev == Order.Status.PENDING_PAYMENT) {
            inventoryService.releaseReservations(order, StockReservation.Status.RELEASED, "Cancelled by customer", user);
        } else {
            inventoryService.restockCancelledPaidOrder(order, user);
        }
        statusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order).fromStatus(prev.name()).toStatus(Order.Status.CANCELLED.name())
                .reason(body != null ? body.getOrDefault("reason", "Cancelled by customer") : "Cancelled by customer")
                .changedBy(user).build());
        return viewMapper.toOrderDto(order, false);
    }

    @GetMapping("/orders/track/{orderNumber}")
    @Transactional(readOnly = true)
    public Map<String, Object> trackOrder(@PathVariable String orderNumber, @RequestParam(required = false) String email) {
        Order o = orderRepository.findByOrderNumber(orderNumber.trim().toUpperCase())
                .orElseThrow(() -> ApiException.notFound("Order not found. Please verify your order number."));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderNumber", o.getOrderNumber());
        out.put("status", o.getStatus().name());
        out.put("paymentStatus", o.getPaymentStatus().name());
        out.put("createdAt", o.getCreatedAt());
        out.put("destinationCity", o.getShippingCity() + ", " + o.getShippingState());
        out.put("history", statusHistoryRepository.findByOrderIdOrderByCreatedAtAsc(o.getId()).stream().map(h -> Map.of(
                "toStatus", h.getToStatus(), "reason", h.getReason() == null ? "" : h.getReason(), "createdAt", h.getCreatedAt()
        )).toList());
        out.put("shipments", viewMapper.toOrderDto(o, false).get("shipments"));
        return out;
    }

    @GetMapping(value = "/orders/{orderNumber}/invoice", produces = MediaType.TEXT_HTML_VALUE)
    @Transactional(readOnly = true)
    public String invoiceHtml(@AuthenticationPrincipal UserPrincipal principal, @PathVariable String orderNumber) {
        Order o = orderRepository.findByOrderNumber(orderNumber).orElseThrow(() -> ApiException.notFound("Order not found."));
        assertOwnerOrAdmin(o, principal);
        String storeName = setting("store.name", "PUNNYAI JEWELERS");
        String storeGstin = setting("store.gstin", "Not Configured");
        String storeAddr = setting("store.address", "Configure in Admin Settings");
        StringBuilder rows = new StringBuilder();
        for (OrderItem oi : o.getItems()) {
            rows.append("<tr><td>").append(esc(oi.getProductNameSnapshot()))
                .append(oi.getVariantLabelSnapshot() != null ? " (" + esc(oi.getVariantLabelSnapshot()) + ")" : "")
                .append("<br><small>SKU: ").append(esc(oi.getSkuSnapshot()))
                .append(" | ").append(esc(oi.getPurityLabelSnapshot()))
                .append(" | ").append(esc(oi.getHallmarkSnapshot()))
                .append(" | Net: ").append(oi.getNetWeightGramsSnapshot()).append("g</small></td>")
                .append("<td style='text-align:right'>").append(oi.getQuantity()).append("</td>")
                .append("<td style='text-align:right'>₹").append(oi.getUnitTaxableSnapshot()).append("</td>")
                .append("<td style='text-align:right'>").append(oi.getTaxPercentSnapshot()).append("%</td>")
                .append("<td style='text-align:right'>₹").append(oi.getLineTotalSnapshot()).append("</td></tr>");
        }
        return "<!doctype html><html><head><meta charset='utf-8'><title>Invoice " + esc(o.getInvoiceNumber()) + "</title>"
                + "<style>body{font-family:Manrope,Arial,sans-serif;max-width:820px;margin:24px auto;padding:24px;color:#1E1E1E}"
                + "h1{font-family:Georgia,serif;color:#0E3B34;margin:0}table{width:100%;border-collapse:collapse;margin-top:20px}"
                + "th,td{border-bottom:1px solid #D9DCE1;padding:10px;text-align:left;vertical-align:top}"
                + "th{background:#0E3B34;color:#FAF6EE}.badge{background:#C9A45C;color:#081F1C;padding:2px 8px;border-radius:4px;font-size:12px;font-weight:700}"
                + "@media print{.no-print{display:none}}</style></head><body>"
                + "<div style='display:flex;justify-content:space-between;align-items:flex-start'>"
                + "<div><h1>" + esc(storeName) + "</h1><p style='margin:4px 0'>GSTIN: " + esc(storeGstin) + "<br>" + esc(storeAddr) + "</p></div>"
                + "<div style='text-align:right'><span class='badge'>" + (Boolean.TRUE.equals(o.getIsDemo()) ? "DEMO INVOICE" : "TAX INVOICE") + "</span>"
                + "<p><strong>" + esc(o.getInvoiceNumber()) + "</strong><br>Order: " + esc(o.getOrderNumber()) + "<br>Date: " + o.getCreatedAt() + "</p></div></div>"
                + "<hr style='border:0;border-top:1px solid #C9A45C;margin:16px 0'>"
                + "<p><strong>Bill / Ship To:</strong> " + esc(o.getShippingName()) + ", " + esc(o.getShippingLine1()) + ", "
                + esc(o.getShippingCity()) + ", " + esc(o.getShippingState()) + " - " + esc(o.getShippingPincode()) + " | Ph: " + esc(o.getShippingPhone()) + "</p>"
                + "<p><strong>Silver Rate Snapshot (999/g):</strong> ₹" + o.getSilverRate999Snapshot() + " &nbsp;|&nbsp; <strong>Payment:</strong> " + o.getPaymentMethod() + " (" + o.getPaymentStatus() + ")</p>"
                + "<table><thead><tr><th>Item & Purity Snapshot</th><th style='text-align:right'>Qty</th><th style='text-align:right'>Taxable/Unit</th><th style='text-align:right'>GST</th><th style='text-align:right'>Line Total</th></tr></thead><tbody>"
                + rows + "</tbody></table>"
                + "<div style='margin-top:20px;text-align:right;line-height:1.8'>"
                + "Subtotal: ₹" + o.getSubtotalAmount() + "<br>Discount: -₹" + o.getDiscountAmount() + "<br>"
                + "Taxable Value: ₹" + o.getTaxableAmount() + "<br>GST Total: ₹" + o.getTaxAmount() + "<br>"
                + "Shipping: ₹" + o.getShippingAmount() + "<br><strong style='font-size:18px;color:#0E3B34'>Grand Total: ₹" + o.getTotalAmount() + "</strong></div>"
                + "<p class='no-print' style='margin-top:24px'><button onclick='window.print()' style='padding:10px 18px;background:#0E3B34;color:#FAF6EE;border:0;cursor:pointer'>Print / Save PDF</button></p>"
                + "</body></html>";
    }

    // ---------- HELPERS ----------
    private void upsertCartItem(Cart cart, User user, CartItemReq req) {
        Product p = productRepository.findById(req.productId()).orElseThrow(() -> ApiException.notFound("Product not found."));
        if (p.getStatus() != Product.Status.ACTIVE) throw ApiException.conflict("Product is unavailable.");
        ProductVariant v = req.variantId() != null ? variantRepository.findById(req.variantId()).orElse(null) : null;
        int avail = (v != null ? inventoryItemRepository.findByProductIdAndVariantId(p.getId(), v.getId()) : inventoryItemRepository.findByProductIdAndVariantIsNull(p.getId()))
                .map(InventoryItem::getAvailableQty).orElse(0);
        CartItem existing = cart.getItems().stream()
                .filter(i -> i.getProduct().getId().equals(p.getId())
                        && Objects.equals(i.getVariant() != null ? i.getVariant().getId() : null, v != null ? v.getId() : null))
                .findFirst().orElse(null);
        int nextQty = (existing != null ? existing.getQuantity() : 0) + req.quantity();
        if (nextQty > avail) {
            throw ApiException.conflict("Only " + avail + " unit(s) currently available in stock.");
        }
        if (existing != null) existing.setQuantity(nextQty);
        else cart.getItems().add(CartItem.builder().cart(cart).product(p).variant(v).quantity(req.quantity()).build());
        cartRepository.save(cart);
    }

    private BigDecimal cartSubtotal(Cart cart, User user) {
        SilverRate rate = pricingService.getCurrentRateOrNull();
        boolean isWs = viewMapper.isApprovedWholesale(user);
        WholesaleProfile wsp = isWs ? viewMapper.getApprovedWholesaleProfile(user) : null;
        return cart.getItems().stream().map(ci -> pricingService.calculate(ci.getProduct(), ci.getVariant(), isWs, wsp, rate)
                .getTaxableAmount().multiply(BigDecimal.valueOf(ci.getQuantity()))).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private Map<String, Object> buildCartDto(Cart cart, User user) {
        if (cart == null || cart.getItems().isEmpty()) {
            return Map.of("items", List.of(), "itemCount", 0, "subtotal", BigDecimal.ZERO,
                    "discount", BigDecimal.ZERO, "tax", BigDecimal.ZERO, "shipping", BigDecimal.ZERO, "total", BigDecimal.ZERO);
        }
        SilverRate rate = pricingService.getCurrentRateOrNull();
        boolean isWs = viewMapper.isApprovedWholesale(user);
        WholesaleProfile wsp = isWs ? viewMapper.getApprovedWholesaleProfile(user) : null;
        BigDecimal subtotal = BigDecimal.ZERO;
        BigDecimal taxTotal = BigDecimal.ZERO;
        int count = 0;
        List<Map<String, Object>> items = new ArrayList<>();
        for (CartItem ci : cart.getItems()) {
            PricingService.PriceBreakdown pb = pricingService.calculate(ci.getProduct(), ci.getVariant(), isWs, wsp, rate);
            BigDecimal qty = BigDecimal.valueOf(ci.getQuantity());
            BigDecimal lineTaxable = PricingService.money(pb.getTaxableAmount().multiply(qty));
            BigDecimal lineTax = PricingService.money(pb.getTaxAmount().multiply(qty));
            subtotal = subtotal.add(lineTaxable);
            taxTotal = taxTotal.add(lineTax);
            count += ci.getQuantity();
            Map<String, Object> im = new LinkedHashMap<>();
            im.put("id", ci.getId());
            im.put("productId", ci.getProduct().getId());
            im.put("slug", ci.getProduct().getSlug());
            im.put("sku", ci.getVariant() != null ? ci.getVariant().getVariantSku() : ci.getProduct().getSku());
            im.put("name", ci.getProduct().getName());
            im.put("modelType", ci.getProduct().getModelType());
            im.put("purityLabel", ci.getProduct().getPurity().getLabel());
            im.put("hallmark", ci.getProduct().getHallmark());
            im.put("isDemo", ci.getProduct().getIsDemo());
            im.put("wholesaleMoq", ci.getProduct().getWholesaleMoq());
            im.put("variantId", ci.getVariant() != null ? ci.getVariant().getId() : null);
            im.put("variantLabel", ci.getVariant() != null ? ci.getVariant().getLabel() : null);
            im.put("quantity", ci.getQuantity());
            im.put("unitPrice", pb.getFinalPrice());
            im.put("unitTaxable", pb.getTaxableAmount());
            im.put("lineTotal", PricingService.money(lineTaxable.add(lineTax)));
            im.put("priceBreakdown", pb);
            items.add(im);
        }
        BigDecimal discount = BigDecimal.ZERO;
        String appliedCode = null;
        if (cart.getCouponCode() != null) {
            try {
                Coupon c = validateCoupon(cart.getCouponCode(), subtotal, isWs);
                discount = computeDiscount(c, subtotal);
                appliedCode = c.getCode();
            } catch (Exception ignored) {}
        }
        BigDecimal taxable = PricingService.money(subtotal.subtract(discount).max(BigDecimal.ZERO));
        BigDecimal ratio = subtotal.compareTo(BigDecimal.ZERO) > 0 ? taxable.divide(subtotal, 6, RoundingMode.HALF_UP) : BigDecimal.ONE;
        BigDecimal tax = PricingService.money(taxTotal.multiply(ratio));
        BigDecimal freeThresh = new BigDecimal(setting("shipping.free_threshold", "2999.00"));
        BigDecimal flatFee = new BigDecimal(setting("shipping.flat_fee", "99.00"));
        BigDecimal shipping = (isWs || taxable.compareTo(freeThresh) >= 0) ? BigDecimal.ZERO : flatFee;
        BigDecimal total = PricingService.money(taxable.add(tax).add(shipping));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("items", items);
        out.put("itemCount", count);
        out.put("couponCode", appliedCode);
        out.put("subtotal", PricingService.money(subtotal));
        out.put("discount", discount);
        out.put("taxable", taxable);
        out.put("tax", tax);
        out.put("shipping", shipping);
        out.put("total", total);
        out.put("freeShippingThreshold", freeThresh);
        out.put("isWholesale", isWs);
        out.put("currentRate999", rate != null ? rate.getRatePerGram999() : null);
        return out;
    }

    private Coupon validateCoupon(String code, BigDecimal subtotal, boolean isWs) {
        Coupon c = couponRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> ApiException.badRequest("Invalid coupon code."));
        if (!Boolean.TRUE.equals(c.getActive())) throw ApiException.badRequest("Coupon is inactive.");
        if (c.getStartsAt() != null && c.getStartsAt().isAfter(Instant.now())) throw ApiException.badRequest("Coupon is not active yet.");
        if (c.getExpiresAt() != null && c.getExpiresAt().isBefore(Instant.now())) throw ApiException.badRequest("Coupon has expired.");
        if (c.getUsageLimit() != null && c.getUsedCount() >= c.getUsageLimit()) throw ApiException.badRequest("Coupon usage limit reached.");
        if (Boolean.TRUE.equals(c.getWholesaleOnly()) && !isWs) throw ApiException.badRequest("Coupon is valid only for approved wholesale accounts.");
        if (Boolean.TRUE.equals(c.getRetailOnly()) && isWs) throw ApiException.badRequest("Coupon is valid only for retail orders.");
        if (subtotal.compareTo(c.getMinOrderAmount()) < 0) {
            throw ApiException.badRequest("Minimum order value for " + c.getCode() + " is INR " + c.getMinOrderAmount() + ".");
        }
        return c;
    }

    private BigDecimal computeDiscount(Coupon c, BigDecimal subtotal) {
        BigDecimal d = c.getDiscountType() == Coupon.DiscountType.FLAT
                ? c.getDiscountValue()
                : subtotal.multiply(c.getDiscountValue()).divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP);
        if (c.getMaxDiscountAmount() != null && d.compareTo(c.getMaxDiscountAmount()) > 0) d = c.getMaxDiscountAmount();
        return PricingService.money(d.min(subtotal));
    }

    private void assertOwnerOrAdmin(Order o, UserPrincipal p) {
        if (!o.getUser().getId().equals(p.getId()) && p.getRole() != User.Role.ADMIN && p.getRole() != User.Role.STAFF) {
            throw ApiException.forbidden("You do not have access to this order.");
        }
    }

    private String setting(String key, String fallback) {
        return storeSettingRepository.findBySettingKey(key).map(StoreSetting::getSettingValue).orElse(fallback);
    }

    private String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private boolean blank(String s) { return s == null || s.isBlank(); }
}
