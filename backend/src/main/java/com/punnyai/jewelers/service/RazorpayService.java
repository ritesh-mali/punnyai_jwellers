package com.punnyai.jewelers.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.common.CryptoUtil;
import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.UUID;

/**
 * Razorpay integration following official docs:
 * - Create Order: POST https://api.razorpay.com/v1/orders (Basic Auth key_id:key_secret)
 * - Checkout Signature: HMAC-SHA256(key_secret, razorpay_order_id + "|" + razorpay_payment_id)
 * - Webhook Signature: HMAC-SHA256(webhook_secret, rawRequestBody) compared with X-Razorpay-Signature
 * - Refunds: POST https://api.razorpay.com/v1/payments/{payment_id}/refunds
 * Falls back to clearly labeled SIMULATED mode when credentials are absent.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RazorpayService {
    private final AppProperties appProperties;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final WebhookEventRepository webhookEventRepository;
    private final InventoryService inventoryService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    public record PaymentInitResult(
            Long paymentId,
            String mode,
            String providerOrderId,
            BigDecimal amount,
            String currency,
            String keyId,
            String simulatedNotice
    ) {}

    @Transactional
    public PaymentInitResult createPaymentOrder(Order order, User actor) {
        if (order.getPaymentMethod() == Order.PaymentMethod.COD) {
            throw ApiException.badRequest("Cash on Delivery orders do not require online payment initiation.");
        }
        if (order.getPaymentStatus() == Order.PaymentStatus.PAID || order.getPaymentStatus() == Order.PaymentStatus.SIMULATED_PAID) {
            throw ApiException.conflict("This order is already paid.");
        }

        long amountPaise = order.getTotalAmount().multiply(BigDecimal.valueOf(100)).longValueExact();
        boolean live = appProperties.getRazorpay().isLiveConfigured();
        Payment.Mode mode = !live ? Payment.Mode.SIMULATED
                : (appProperties.getRazorpay().getKeyId().startsWith("rzp_live_") ? Payment.Mode.LIVE : Payment.Mode.TEST);

        String providerOrderId;
        String rawPayload;
        if (!live) {
            providerOrderId = "sim_order_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            rawPayload = "{\"mode\":\"SIMULATED\",\"amount\":" + amountPaise + ",\"currency\":\"INR\"}";
        } else {
            try {
                String auth = Base64.getEncoder().encodeToString(
                        (appProperties.getRazorpay().getKeyId() + ":" + appProperties.getRazorpay().getKeySecret())
                                .getBytes(StandardCharsets.UTF_8));
                String body = objectMapper.writeValueAsString(Map.of(
                        "amount", amountPaise,
                        "currency", "INR",
                        "receipt", order.getOrderNumber(),
                        "notes", Map.of("orderNumber", order.getOrderNumber(), "orderId", String.valueOf(order.getId()))
                ));
                HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.razorpay.com/v1/orders"))
                        .header("Authorization", "Basic " + auth)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    log.error("Razorpay create order failed: {} {}", resp.statusCode(), resp.body());
                    throw ApiException.badRequest("Could not create Razorpay order. Provider returned status " + resp.statusCode());
                }
                JsonNode node = objectMapper.readTree(resp.body());
                providerOrderId = node.path("id").asText();
                rawPayload = resp.body();
            } catch (ApiException e) {
                throw e;
            } catch (Exception e) {
                throw ApiException.badRequest("Failed to communicate with Razorpay: " + e.getMessage());
            }
        }

        Payment payment = paymentRepository.save(Payment.builder()
                .order(order)
                .provider(Payment.Provider.RAZORPAY)
                .mode(mode)
                .providerOrderId(providerOrderId)
                .amount(order.getTotalAmount())
                .currency("INR")
                .status(Payment.Status.CREATED)
                .rawPayload(rawPayload)
                .build());

        return new PaymentInitResult(
                payment.getId(),
                mode.name(),
                providerOrderId,
                order.getTotalAmount(),
                "INR",
                live ? appProperties.getRazorpay().getKeyId() : "SIMULATED_NO_KEY",
                live ? null : "SIMULATED: Razorpay API keys are not configured. No real money is charged."
        );
    }

    @Transactional
    public Order verifyCheckoutSignature(String providerOrderId, String providerPaymentId, String signature, boolean simulateSuccess, User actor) {
        Payment payment = paymentRepository.findByProviderOrderId(providerOrderId)
                .orElseThrow(() -> ApiException.notFound("Payment record not found for order reference."));
        Order order = payment.getOrder();

        if (!order.getUser().getId().equals(actor.getId()) && actor.getRole() != User.Role.ADMIN && actor.getRole() != User.Role.STAFF) {
            throw ApiException.forbidden("You cannot verify a payment for another customer's order.");
        }

        // Idempotent guard
        if (payment.getStatus() == Payment.Status.CAPTURED || payment.getStatus() == Payment.Status.SIMULATED_CAPTURED) {
            return order;
        }

        if (payment.getMode() == Payment.Mode.SIMULATED) {
            if (!simulateSuccess) {
                return markPaymentFailed(payment, order, "SIMULATED payment declined by user test action", actor);
            }
            String simPayId = providerPaymentId != null && !providerPaymentId.isBlank()
                    ? providerPaymentId : "sim_pay_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            payment.setProviderPaymentId(simPayId);
            payment.setProviderSignature("SIMULATED_SIGNATURE");
            payment.setStatus(Payment.Status.SIMULATED_CAPTURED);
            payment.setVerifiedAt(Instant.now());
            paymentRepository.save(payment);
            return finalizePaidOrder(order, payment, true, actor, "SIMULATED payment confirmed");
        }

        String expected = CryptoUtil.hmacSha256Hex(
                appProperties.getRazorpay().getKeySecret(),
                providerOrderId + "|" + providerPaymentId
        );
        if (!CryptoUtil.constantTimeEquals(expected, signature)) {
            markPaymentFailed(payment, order, "Invalid Razorpay HMAC signature", actor);
            throw ApiException.badRequest("Payment signature verification failed.");
        }

        payment.setProviderPaymentId(providerPaymentId);
        payment.setProviderSignature(signature);
        payment.setStatus(Payment.Status.CAPTURED);
        payment.setVerifiedAt(Instant.now());
        paymentRepository.save(payment);
        return finalizePaidOrder(order, payment, false, actor, "Razorpay HMAC signature verified");
    }

    @Transactional
    public String processWebhook(String rawBody, String signatureHeader, String eventIdHeader) {
        String secret = appProperties.getRazorpay().getWebhookSecret();
        boolean signatureValid = false;
        if (secret != null && !secret.isBlank() && signatureHeader != null && !signatureHeader.isBlank()) {
            String computed = CryptoUtil.hmacSha256Hex(secret, rawBody);
            signatureValid = CryptoUtil.constantTimeEquals(computed, signatureHeader);
        }

        String eventId = eventIdHeader != null && !eventIdHeader.isBlank()
                ? eventIdHeader : CryptoUtil.sha256Hex(rawBody);
        String parsedEventType = "unknown";
        JsonNode root;
        try {
            root = objectMapper.readTree(rawBody);
            parsedEventType = root.path("event").asText("unknown");
        } catch (Exception e) {
            throw ApiException.badRequest("Invalid JSON webhook payload.");
        }
        final String eventType = parsedEventType;

        if (webhookEventRepository.existsByProviderAndEventId("RAZORPAY", eventId)) {
            return "duplicate_ignored";
        }

        WebhookEvent event = webhookEventRepository.save(WebhookEvent.builder()
                .provider("RAZORPAY")
                .eventId(eventId)
                .eventType(eventType)
                .signatureValid(signatureValid)
                .payload(rawBody)
                .processed(false)
                .build());

        if (!signatureValid) {
            event.setProcessingNote("Rejected: invalid X-Razorpay-Signature");
            webhookEventRepository.save(event);
            throw ApiException.unauthorized("Invalid webhook signature.");
        }

        try {
            if ("payment.captured".equals(eventType) || "order.paid".equals(eventType)) {
                JsonNode payEntity = root.path("payload").path("payment").path("entity");
                String rzpOrderId = payEntity.path("order_id").asText(null);
                String rzpPaymentId = payEntity.path("id").asText(null);
                if (rzpOrderId != null) {
                    paymentRepository.findByProviderOrderId(rzpOrderId).ifPresent(p -> {
                        if (p.getStatus() != Payment.Status.CAPTURED && p.getStatus() != Payment.Status.SIMULATED_CAPTURED) {
                            p.setProviderPaymentId(rzpPaymentId);
                            p.setStatus(Payment.Status.CAPTURED);
                            p.setVerifiedAt(Instant.now());
                            paymentRepository.save(p);
                            finalizePaidOrder(p.getOrder(), p, false, null, "Confirmed via Razorpay webhook " + eventType);
                        }
                    });
                }
            } else if ("payment.failed".equals(eventType)) {
                JsonNode payEntity = root.path("payload").path("payment").path("entity");
                String rzpOrderId = payEntity.path("order_id").asText(null);
                String desc = payEntity.path("error_description").asText("Payment failed");
                if (rzpOrderId != null) {
                    paymentRepository.findByProviderOrderId(rzpOrderId).ifPresent(p ->
                            markPaymentFailed(p, p.getOrder(), desc, null));
                }
            }
            event.setProcessed(true);
            event.setProcessingNote("Processed successfully");
            webhookEventRepository.save(event);
            return "processed";
        } catch (Exception e) {
            event.setProcessingNote("Error: " + e.getMessage());
            webhookEventRepository.save(event);
            throw e;
        }
    }

    @Transactional
    public Refund createRefund(Long orderId, BigDecimal amount, String reason, User actor) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found."));
        Payment payment = paymentRepository.findByOrderIdOrderByCreatedAtDesc(orderId).stream()
                .filter(p -> p.getStatus() == Payment.Status.CAPTURED
                        || p.getStatus() == Payment.Status.SIMULATED_CAPTURED
                        || p.getStatus() == Payment.Status.PARTIALLY_REFUNDED)
                .findFirst()
                .orElseThrow(() -> ApiException.conflict("No captured payment found for refund."));

        BigDecimal alreadyRefunded = order.getRefundedAmount() == null ? BigDecimal.ZERO : order.getRefundedAmount();
        BigDecimal remaining = payment.getAmount().subtract(alreadyRefunded);
        BigDecimal refundAmt = (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) ? remaining : PricingService.money(amount);
        if (refundAmt.compareTo(remaining) > 0) {
            throw ApiException.badRequest("Refund amount exceeds remaining refundable amount (INR " + remaining + ").");
        }

        boolean live = payment.getMode() != Payment.Mode.SIMULATED && appProperties.getRazorpay().isLiveConfigured();
        String providerRefundId;
        Refund.Status status;
        if (!live) {
            providerRefundId = "sim_rfnd_" + UUID.randomUUID().toString().replace("-", "").substring(0, 14);
            status = Refund.Status.SIMULATED_PROCESSED;
        } else {
            try {
                long paise = refundAmt.multiply(BigDecimal.valueOf(100)).longValueExact();
                String auth = Base64.getEncoder().encodeToString(
                        (appProperties.getRazorpay().getKeyId() + ":" + appProperties.getRazorpay().getKeySecret())
                                .getBytes(StandardCharsets.UTF_8));
                String body = objectMapper.writeValueAsString(Map.of(
                        "amount", paise,
                        "speed", "normal",
                        "notes", Map.of("reason", reason == null ? "Order refund" : reason)
                ));
                HttpRequest req = HttpRequest.newBuilder(
                                URI.create("https://api.razorpay.com/v1/payments/" + payment.getProviderPaymentId() + "/refunds"))
                        .header("Authorization", "Basic " + auth)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    throw ApiException.badRequest("Razorpay refund failed: " + resp.body());
                }
                providerRefundId = objectMapper.readTree(resp.body()).path("id").asText();
                status = Refund.Status.PROCESSED;
            } catch (ApiException e) {
                throw e;
            } catch (Exception e) {
                throw ApiException.badRequest("Razorpay refund error: " + e.getMessage());
            }
        }

        Refund refund = refundRepository.save(Refund.builder()
                .order(order)
                .payment(payment)
                .providerRefundId(providerRefundId)
                .mode(live ? payment.getMode() : Payment.Mode.SIMULATED)
                .amount(refundAmt)
                .reason(reason)
                .status(status)
                .createdBy(actor)
                .build());

        BigDecimal newRefunded = alreadyRefunded.add(refundAmt);
        order.setRefundedAmount(newRefunded);
        boolean full = newRefunded.compareTo(payment.getAmount()) >= 0;
        String prevStatus = order.getStatus().name();
        order.setStatus(full ? Order.Status.REFUNDED : Order.Status.PARTIALLY_REFUNDED);
        order.setPaymentStatus(full ? Order.PaymentStatus.REFUNDED : Order.PaymentStatus.PARTIALLY_REFUNDED);
        orderRepository.save(order);

        payment.setStatus(full ? Payment.Status.REFUNDED : Payment.Status.PARTIALLY_REFUNDED);
        paymentRepository.save(payment);

        statusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order).fromStatus(prevStatus).toStatus(order.getStatus().name())
                .reason((live ? "" : "[SIMULATED] ") + "Refund of INR " + refundAmt + (reason != null ? ": " + reason : ""))
                .changedBy(actor).build());

        auditService.log(actor, "REFUND_CREATED", "ORDER", order.getOrderNumber(),
                "mode=" + refund.getMode() + " amount=" + refundAmt + " ref=" + providerRefundId);

        notificationService.notifyAllChannels(
                "REFUND:" + refund.getId(), order.getUser(), "REFUND_PROCESSED",
                "Refund update for order " + order.getOrderNumber(),
                "A " + (live ? "" : "SIMULATED ") + "refund of INR " + refundAmt + " has been processed for order " + order.getOrderNumber() + "."
        );
        return refund;
    }

    private Order finalizePaidOrder(Order order, Payment payment, boolean simulated, User actor, String note) {
        String prev = order.getStatus().name();
        boolean stockSecured = inventoryService.consumeReservationsOrRecheck(order, actor);
        order.setPaymentStatus(simulated ? Order.PaymentStatus.SIMULATED_PAID : Order.PaymentStatus.PAID);

        if (!stockSecured) {
            // Late payment arrived after reservation expired and stock is gone -> flag for refund!
            order.setStatus(Order.Status.FLAGGED_FOR_REFUND);
            orderRepository.save(order);
            statusHistoryRepository.save(OrderStatusHistory.builder()
                    .order(order).fromStatus(prev).toStatus(Order.Status.FLAGGED_FOR_REFUND.name())
                    .reason("Payment arrived after reservation expired and stock is unavailable. Flagged for refund.")
                    .changedBy(actor).build());
            notificationService.notifyAllChannels(
                    "ORDER_FLAGGED:" + order.getId(), order.getUser(), "ORDER_FLAGGED_FOR_REFUND",
                    "Order " + order.getOrderNumber() + " flagged for refund",
                    "We received your " + (simulated ? "SIMULATED " : "") + "payment, but stock is no longer available. Our team will process a refund promptly."
            );
            return order;
        }

        order.setStatus(Order.Status.CONFIRMED);
        orderRepository.save(order);
        statusHistoryRepository.save(OrderStatusHistory.builder()
                .order(order).fromStatus(prev).toStatus(Order.Status.CONFIRMED.name())
                .reason(note).changedBy(actor).build());

        notificationService.notifyAllChannels(
                "ORDER_PAID:" + order.getId(), order.getUser(), "PAYMENT_CONFIRMED",
                "Order " + order.getOrderNumber() + " confirmed",
                "Thank you! Your " + (simulated ? "SIMULATED " : "") + "payment of INR " + order.getTotalAmount() + " for order " + order.getOrderNumber() + " is confirmed."
        );
        return order;
    }

    private Order markPaymentFailed(Payment payment, Order order, String reason, User actor) {
        payment.setStatus(Payment.Status.FAILED);
        payment.setFailureReason(reason);
        paymentRepository.save(payment);
        if (order.getStatus() == Order.Status.PENDING_PAYMENT) {
            String prev = order.getStatus().name();
            order.setStatus(Order.Status.PAYMENT_FAILED);
            order.setPaymentStatus(Order.PaymentStatus.FAILED);
            orderRepository.save(order);
            inventoryService.releaseReservations(order, StockReservation.Status.RELEASED, "Payment failed", actor);
            statusHistoryRepository.save(OrderStatusHistory.builder()
                    .order(order).fromStatus(prev).toStatus(Order.Status.PAYMENT_FAILED.name())
                    .reason(reason).changedBy(actor).build());
        }
        return order;
    }
}
