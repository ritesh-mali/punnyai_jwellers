package com.punnyai.jewelers.controller;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.Shipment;
import com.punnyai.jewelers.entity.ShipmentEvent;
import com.punnyai.jewelers.entity.WebhookEvent;
import com.punnyai.jewelers.repository.ShipmentEventRepository;
import com.punnyai.jewelers.repository.ShipmentRepository;
import com.punnyai.jewelers.repository.WebhookEventRepository;
import com.punnyai.jewelers.service.RazorpayService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/webhooks")
@RequiredArgsConstructor
public class WebhookController {
    private final RazorpayService razorpayService;
    private final AppProperties appProperties;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final WebhookEventRepository webhookEventRepository;
    private final ObjectMapper objectMapper;

    /**
     * Preserves exact raw request body string for HMAC-SHA256 verification against X-Razorpay-Signature.
     */
    @PostMapping("/razorpay")
    public ResponseEntity<Map<String, Object>> razorpayWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "X-Razorpay-Signature", required = false) String signature,
            @RequestHeader(value = "X-Razorpay-Event-Id", required = false) String eventId
    ) {
        String result = razorpayService.processWebhook(rawBody, signature, eventId);
        return ResponseEntity.ok(Map.of("status", result));
    }

    @PostMapping("/shiprocket")
    @Transactional
    public ResponseEntity<Map<String, Object>> shiprocketWebhook(
            @RequestBody String rawBody,
            @RequestHeader(value = "x-api-key", required = false) String token
    ) {
        String configured = appProperties.getShiprocket().getWebhookToken();
        if (configured != null && !configured.isBlank() && !configured.equals(token)) {
            throw ApiException.unauthorized("Invalid Shiprocket webhook token.");
        }
        try {
            JsonNode root = objectMapper.readTree(rawBody);
            String awb = root.path("awb").asText("");
            String status = root.path("current_status").asText("UPDATED");
            String eventId = awb + ":" + status + ":" + rawBody.hashCode();
            if (webhookEventRepository.existsByProviderAndEventId("SHIPROCKET", eventId)) {
                return ResponseEntity.ok(Map.of("status", "duplicate_ignored"));
            }
            webhookEventRepository.save(WebhookEvent.builder()
                    .provider("SHIPROCKET").eventId(eventId).eventType(status)
                    .signatureValid(true).payload(rawBody).processed(true).build());
            if (!awb.isBlank()) {
                shipmentRepository.findByAwbCode(awb).ifPresent(s -> {
                    s.setStatus(status);
                    shipmentRepository.save(s);
                    shipmentEventRepository.save(ShipmentEvent.builder()
                            .shipment(s).status(status).location(root.path("location").asText(""))
                            .activity("Webhook update: " + status).eventTime(Instant.now()).build());
                });
            }
            return ResponseEntity.ok(Map.of("status", "processed"));
        } catch (Exception e) {
            throw ApiException.badRequest("Invalid Shiprocket webhook payload.");
        }
    }
}
