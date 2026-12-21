package com.punnyai.jewelers.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.punnyai.jewelers.common.ApiException;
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
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Shiprocket integration following official docs (https://apiv2.shiprocket.in/v1/external):
 * - Auth: POST /auth/login (token valid ~10 days)
 * - Serviceability: GET /courier/serviceability/
 * - Create order: POST /orders/create/adhoc
 * - Assign AWB: POST /courier/assign/awb
 * - Generate label: POST /courier/generate/label
 * - Generate manifest: POST /manifests/generate
 * - Generate pickup: POST /courier/generate/pickup
 * - Track by AWB: GET /courier/track/awb/{awb_code}
 * IMPORTANT: Creating a shipment does NOT mark an order as SHIPPED.
 * Runs in clearly labeled SIMULATED mode when credentials are absent.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShiprocketService {
    private static final String BASE = "https://apiv2.shiprocket.in/v1/external";

    private final AppProperties appProperties;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newHttpClient();
    private volatile String cachedToken;
    private volatile Instant tokenExpiresAt = Instant.EPOCH;

    public record CourierOption(String courierId, String courierName, BigDecimal rate, String estimatedDays, boolean codAvailable, String mode) {}

    private synchronized String getToken() {
        if (cachedToken != null && Instant.now().isBefore(tokenExpiresAt)) {
            return cachedToken;
        }
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "email", appProperties.getShiprocket().getEmail(),
                    "password", appProperties.getShiprocket().getPassword()
            ));
            HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/auth/login"))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw ApiException.badRequest("Shiprocket auth failed: HTTP " + resp.statusCode());
            }
            String token = objectMapper.readTree(resp.body()).path("token").asText();
            cachedToken = token;
            tokenExpiresAt = Instant.now().plus(9, ChronoUnit.DAYS);
            return token;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("Failed to authenticate with Shiprocket: " + e.getMessage());
        }
    }

    public List<CourierOption> checkServiceability(String pickupPostcode, String deliveryPostcode, BigDecimal weightKg, boolean cod) {
        if (deliveryPostcode == null || !deliveryPostcode.matches("\\d{6}")) {
            throw ApiException.badRequest("Please enter a valid 6-digit Indian pincode.");
        }
        if (!appProperties.getShiprocket().isLiveConfigured()) {
            return List.of(
                    new CourierOption("SIM-BLUEDART", "BlueDart Insured Air (SIMULATED)", new BigDecimal("149.00"), "2-4 business days", cod, "SIMULATED"),
                    new CourierOption("SIM-DELHIVERY", "Delhivery Express (SIMULATED)", new BigDecimal("99.00"), "3-6 business days", cod, "SIMULATED"),
                    new CourierOption("SIM-DTDC", "DTDC Standard (SIMULATED)", new BigDecimal("79.00"), "4-7 business days", false, "SIMULATED")
            );
        }
        try {
            String url = BASE + "/courier/serviceability/?pickup_postcode=" + pickupPostcode
                    + "&delivery_postcode=" + deliveryPostcode
                    + "&weight=" + (weightKg == null ? "0.25" : weightKg)
                    + "&cod=" + (cod ? 1 : 0);
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .header("Authorization", "Bearer " + getToken())
                    .GET().build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw ApiException.badRequest("Shiprocket serviceability error: HTTP " + resp.statusCode());
            }
            List<CourierOption> out = new ArrayList<>();
            JsonNode arr = objectMapper.readTree(resp.body()).path("data").path("available_courier_companies");
            if (arr.isArray()) {
                for (JsonNode c : arr) {
                    out.add(new CourierOption(
                            c.path("courier_company_id").asText(),
                            c.path("courier_name").asText(),
                            new BigDecimal(c.path("rate").asText("0")),
                            c.path("etd").asText("3-6 days"),
                            c.path("cod").asInt(0) == 1,
                            "LIVE"
                    ));
                }
            }
            return out;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("Serviceability lookup failed: " + e.getMessage());
        }
    }

    @Transactional
    public Shipment createShipment(Long orderId, String courierId, String courierName, BigDecimal weightKg, User actor) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> ApiException.notFound("Order not found."));
        if (order.getStatus() == Order.Status.CANCELLED || order.getStatus() == Order.Status.PAYMENT_FAILED
                || order.getStatus() == Order.Status.REFUNDED) {
            throw ApiException.conflict("Cannot create shipment for order in status " + order.getStatus());
        }

        boolean live = appProperties.getShiprocket().isLiveConfigured();
        BigDecimal wt = weightKg == null ? new BigDecimal("0.250") : weightKg;

        String srOrderId;
        String srShipId;
        if (!live) {
            srOrderId = "SIM-SR-" + order.getId() + "-" + System.currentTimeMillis() % 10000;
            srShipId = "SIM-SHP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
        } else {
            try {
                List<Map<String, Object>> items = order.getItems().stream().map(oi -> Map.<String, Object>of(
                        "name", oi.getProductNameSnapshot(),
                        "sku", oi.getSkuSnapshot(),
                        "units", oi.getQuantity(),
                        "selling_price", oi.getUnitFinalPriceSnapshot()
                )).toList();
                Map<String, Object> payload = new LinkedHashMap<>();
                payload.put("order_id", order.getOrderNumber());
                payload.put("order_date", LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")));
                payload.put("pickup_location", appProperties.getShiprocket().getPickupLocation());
                payload.put("billing_customer_name", order.getShippingName());
                payload.put("billing_last_name", "");
                payload.put("billing_address", order.getShippingLine1());
                payload.put("billing_city", order.getShippingCity());
                payload.put("billing_pincode", order.getShippingPincode());
                payload.put("billing_state", order.getShippingState());
                payload.put("billing_country", "India");
                payload.put("billing_email", order.getUser().getEmail());
                payload.put("billing_phone", order.getShippingPhone());
                payload.put("shipping_is_billing", true);
                payload.put("order_items", items);
                payload.put("payment_method", order.getPaymentMethod() == Order.PaymentMethod.COD ? "COD" : "Prepaid");
                payload.put("sub_total", order.getTotalAmount());
                payload.put("length", 12);
                payload.put("breadth", 10);
                payload.put("height", 6);
                payload.put("weight", wt);

                HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/orders/create/adhoc"))
                        .header("Authorization", "Bearer " + getToken())
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(payload)))
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                    throw ApiException.badRequest("Shiprocket create order failed: " + resp.body());
                }
                JsonNode node = objectMapper.readTree(resp.body());
                srOrderId = node.path("order_id").asText();
                srShipId = node.path("shipment_id").asText();
            } catch (ApiException e) {
                throw e;
            } catch (Exception e) {
                throw ApiException.badRequest("Failed to create Shiprocket order: " + e.getMessage());
            }
        }

        // NOTE: Intentionally does NOT change order.status to SHIPPED!
        Shipment shipment = shipmentRepository.save(Shipment.builder()
                .order(order)
                .provider("SHIPROCKET")
                .mode(live ? Shipment.Mode.LIVE : Shipment.Mode.SIMULATED)
                .shiprocketOrderId(srOrderId)
                .shiprocketShipmentId(srShipId)
                .courierId(courierId != null ? courierId : (live ? null : "SIM-BLUEDART"))
                .courierName(courierName != null ? courierName : (live ? "Pending AWB" : "BlueDart Insured Air (SIMULATED)"))
                .status("CREATED")
                .weightKg(wt)
                .build());

        shipmentEventRepository.save(ShipmentEvent.builder()
                .shipment(shipment)
                .status("CREATED")
                .location("Origin")
                .activity((live ? "" : "[SIMULATED] ") + "Shipment record created. Order is NOT yet shipped until pickup/dispatch.")
                .eventTime(Instant.now())
                .build());

        auditService.log(actor, "SHIPMENT_CREATED", "ORDER", order.getOrderNumber(),
                "mode=" + shipment.getMode() + " shipmentId=" + srShipId + " (order NOT marked SHIPPED)");
        return shipment;
    }

    @Transactional
    public Shipment assignAwb(Long shipmentId, String courierId, User actor) {
        Shipment s = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("Shipment not found."));
        if (s.getMode() == Shipment.Mode.SIMULATED) {
            String awb = "SIMAWB" + (10000000 + Math.abs(UUID.randomUUID().hashCode() % 89999999));
            s.setAwbCode(awb);
            if (courierId != null && !courierId.isBlank()) s.setCourierId(courierId);
            s.setStatus("AWB_ASSIGNED");
            s.setTrackingUrl("/track-order?order=" + s.getOrder().getOrderNumber());
            shipmentRepository.save(s);
            addEvent(s, "AWB_ASSIGNED", "Origin Hub", "[SIMULATED] AWB assigned: " + awb);
            auditService.log(actor, "AWB_ASSIGNED", "SHIPMENT", String.valueOf(s.getId()), "SIMULATED awb=" + awb);
            return s;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("shipment_id", Long.parseLong(s.getShiprocketShipmentId()));
            if (courierId != null && !courierId.isBlank()) body.put("courier_id", courierId);
            HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/courier/assign/awb"))
                    .header("Authorization", "Bearer " + getToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                throw ApiException.badRequest("Assign AWB failed: " + resp.body());
            }
            JsonNode data = objectMapper.readTree(resp.body()).path("response").path("data");
            s.setAwbCode(data.path("awb_code").asText());
            s.setCourierName(data.path("courier_name").asText(s.getCourierName()));
            s.setStatus("AWB_ASSIGNED");
            shipmentRepository.save(s);
            addEvent(s, "AWB_ASSIGNED", "Origin Hub", "AWB assigned: " + s.getAwbCode());
            return s;
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw ApiException.badRequest("AWB assignment error: " + e.getMessage());
        }
    }

    @Transactional
    public Shipment generateLabel(Long shipmentId, User actor) {
        Shipment s = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("Shipment not found."));
        if (s.getMode() == Shipment.Mode.SIMULATED) {
            s.setLabelUrl("/api/v1/admin/shipments/" + s.getId() + "/simulated-label");
            shipmentRepository.save(s);
            addEvent(s, "LABEL_GENERATED", "Origin Hub", "[SIMULATED] Shipping label generated.");
            return s;
        }
        try {
            String body = objectMapper.writeValueAsString(Map.of("shipment_id", List.of(Long.parseLong(s.getShiprocketShipmentId()))));
            HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/courier/generate/label"))
                    .header("Authorization", "Bearer " + getToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            s.setLabelUrl(objectMapper.readTree(resp.body()).path("label_url").asText());
            shipmentRepository.save(s);
            return s;
        } catch (Exception e) {
            throw ApiException.badRequest("Label generation failed: " + e.getMessage());
        }
    }

    @Transactional
    public Shipment generateManifest(Long shipmentId, User actor) {
        Shipment s = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("Shipment not found."));
        if (s.getMode() == Shipment.Mode.SIMULATED) {
            s.setManifestUrl("/api/v1/admin/shipments/" + s.getId() + "/simulated-manifest");
            shipmentRepository.save(s);
            addEvent(s, "MANIFEST_GENERATED", "Origin Hub", "[SIMULATED] Pickup manifest generated.");
            return s;
        }
        try {
            String body = objectMapper.writeValueAsString(Map.of("shipment_id", List.of(Long.parseLong(s.getShiprocketShipmentId()))));
            HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/manifests/generate"))
                    .header("Authorization", "Bearer " + getToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            s.setManifestUrl(objectMapper.readTree(resp.body()).path("manifest_url").asText());
            shipmentRepository.save(s);
            return s;
        } catch (Exception e) {
            throw ApiException.badRequest("Manifest generation failed: " + e.getMessage());
        }
    }

    @Transactional
    public Shipment schedulePickup(Long shipmentId, User actor) {
        Shipment s = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("Shipment not found."));
        if (s.getMode() == Shipment.Mode.SIMULATED) {
            s.setPickupScheduledAt(Instant.now().plus(1, ChronoUnit.DAYS));
            s.setPickupToken("SIM-PKP-" + (10000 + Math.abs(UUID.randomUUID().hashCode() % 89999)));
            s.setStatus("PICKUP_SCHEDULED");
            shipmentRepository.save(s);
            addEvent(s, "PICKUP_SCHEDULED", "Store / Warehouse", "[SIMULATED] Pickup scheduled. Token: " + s.getPickupToken());
            return s;
        }
        try {
            String body = objectMapper.writeValueAsString(Map.of("shipment_id", List.of(Long.parseLong(s.getShiprocketShipmentId()))));
            HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/courier/generate/pickup"))
                    .header("Authorization", "Bearer " + getToken())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            JsonNode node = objectMapper.readTree(resp.body());
            s.setPickupScheduledAt(Instant.now());
            s.setPickupToken(node.path("response").path("pickup_token_number").asText("SCHEDULED"));
            s.setStatus("PICKUP_SCHEDULED");
            shipmentRepository.save(s);
            addEvent(s, "PICKUP_SCHEDULED", "Warehouse", "Pickup scheduled via Shiprocket.");
            return s;
        } catch (Exception e) {
            throw ApiException.badRequest("Pickup scheduling failed: " + e.getMessage());
        }
    }

    @Transactional
    public Shipment cancelShipment(Long shipmentId, User actor) {
        Shipment s = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("Shipment not found."));
        s.setStatus("CANCELLED");
        shipmentRepository.save(s);
        addEvent(s, "CANCELLED", "System", (s.getMode() == Shipment.Mode.SIMULATED ? "[SIMULATED] " : "") + "Shipment cancelled.");
        auditService.log(actor, "SHIPMENT_CANCELLED", "SHIPMENT", String.valueOf(s.getId()), s.getStatus());
        return s;
    }

    @Transactional
    public Shipment markRto(Long shipmentId, User actor) {
        Shipment s = shipmentRepository.findById(shipmentId)
                .orElseThrow(() -> ApiException.notFound("Shipment not found."));
        s.setIsRto(true);
        s.setStatus("RTO_INITIATED");
        shipmentRepository.save(s);
        addEvent(s, "RTO_INITIATED", "Destination Hub", (s.getMode() == Shipment.Mode.SIMULATED ? "[SIMULATED] " : "") + "Return to origin initiated.");
        Order order = s.getOrder();
        if (order.getStatus() == Order.Status.SHIPPED || order.getStatus() == Order.Status.IN_TRANSIT
                || order.getStatus() == Order.Status.OUT_FOR_DELIVERY) {
            String prev = order.getStatus().name();
            order.setStatus(Order.Status.RTO_INITIATED);
            orderRepository.save(order);
            statusHistoryRepository.save(OrderStatusHistory.builder()
                    .order(order).fromStatus(prev).toStatus(Order.Status.RTO_INITIATED.name())
                    .reason("RTO initiated on shipment " + s.getAwbCode()).changedBy(actor).build());
        }
        return s;
    }

    private void addEvent(Shipment s, String status, String location, String activity) {
        shipmentEventRepository.save(ShipmentEvent.builder()
                .shipment(s).status(status).location(location).activity(activity).eventTime(Instant.now()).build());
    }
}
