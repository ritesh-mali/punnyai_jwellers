package com.punnyai.jewelers.service;

import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.*;

@Service
@RequiredArgsConstructor
public class ViewMapper {
    private final PricingService pricingService;
    private final InventoryItemRepository inventoryItemRepository;
    private final ReviewRepository reviewRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ShipmentRepository shipmentRepository;
    private final ShipmentEventRepository shipmentEventRepository;
    private final WholesaleProfileRepository wholesaleProfileRepository;
    private final ProductMediaRepository productMediaRepository;
    private final ProductVariantRepository productVariantRepository;

    public boolean isApprovedWholesale(User user) {
        if (user == null || user.getRole() != User.Role.WHOLESALE_CUSTOMER) return false;
        return wholesaleProfileRepository.findByUserId(user.getId())
                .map(ws -> ws.getStatus() == WholesaleProfile.Status.APPROVED)
                .orElse(false);
    }

    public WholesaleProfile getApprovedWholesaleProfile(User user) {
        if (user == null || user.getRole() != User.Role.WHOLESALE_CUSTOMER) return null;
        return wholesaleProfileRepository.findByUserId(user.getId())
                .filter(ws -> ws.getStatus() == WholesaleProfile.Status.APPROVED)
                .orElse(null);
    }

    public Map<String, Object> toUserDto(User u) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", u.getId());
        m.put("fullName", u.getFullName());
        m.put("email", u.getEmail());
        m.put("phone", u.getPhone());
        m.put("role", u.getRole().name());
        m.put("active", u.getActive());
        m.put("preferredLang", u.getPreferredLang());
        m.put("isDemo", u.getIsDemo());
        m.put("createdAt", u.getCreatedAt());
        if (u.getRole() == User.Role.WHOLESALE_CUSTOMER) {
            wholesaleProfileRepository.findByUserId(u.getId()).ifPresent(ws -> {
                m.put("wholesaleStatus", ws.getStatus().name());
                m.put("wholesaleDiscountPercent", ws.getDiscountPercent());
                m.put("businessName", ws.getBusinessName());
            });
        }
        return m;
    }

    public Map<String, Object> toProductCard(Product p, User viewer, SilverRate rate) {
        boolean ws = isApprovedWholesale(viewer);
        WholesaleProfile wsp = ws ? getApprovedWholesaleProfile(viewer) : null;
        PricingService.PriceBreakdown pb = pricingService.calculate(p, null, ws, wsp, rate);
        int available = computeTotalAvailable(p);
        List<ProductMedia> media = productMediaRepository.findByProductIdOrderByDisplayOrderAscIdAsc(p.getId());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("sku", p.getSku());
        m.put("name", p.getName());
        m.put("slug", p.getSlug());
        m.put("categoryId", p.getCategory().getId());
        m.put("categoryName", p.getCategory().getName());
        m.put("categorySlug", p.getCategory().getSlug());
        m.put("purityLabel", p.getPurity().getLabel());
        m.put("purityCode", p.getPurity().getCode());
        m.put("fineness", p.getPurity().getFineness());
        m.put("hallmark", p.getHallmark());
        m.put("huid", Boolean.TRUE.equals(p.getHuidVerified()) ? p.getHuid() : null);
        m.put("huidVerified", p.getHuidVerified());
        m.put("netWeightGrams", p.getNetWeightGrams());
        m.put("modelType", p.getModelType());
        m.put("glbUrl", p.getGlbUrl());
        m.put("featured", p.getFeatured());
        m.put("bestseller", p.getBestseller());
        m.put("isNewArrival", p.getIsNewArrival());
        m.put("onSale", p.getOnSale());
        m.put("saleDiscountPercent", p.getSaleDiscountPercent());
        m.put("status", p.getStatus().name());
        m.put("isDemo", p.getIsDemo());
        m.put("availableStock", available);
        m.put("inStock", available > 0);
        m.put("lowStock", available > 0 && available <= p.getLowStockThreshold());
        m.put("wholesaleEnabled", p.getWholesaleEnabled());
        m.put("wholesaleMoq", p.getWholesaleMoq());
        m.put("price", pb);
        m.put("images", media.stream().filter(x -> x.getMediaType() == ProductMedia.MediaType.IMAGE)
                .map(x -> Map.of("id", x.getId(), "url", x.getUrl(), "alt", x.getAltText() == null ? p.getName() : x.getAltText(), "primary", x.getIsPrimary())).toList());
        return m;
    }

    public Map<String, Object> toProductDetail(Product p, User viewer, SilverRate rate) {
        Map<String, Object> m = toProductCard(p, viewer, rate);
        boolean ws = isApprovedWholesale(viewer);
        WholesaleProfile wsp = ws ? getApprovedWholesaleProfile(viewer) : null;
        m.put("shortDescription", p.getShortDescription());
        m.put("description", p.getDescription());
        m.put("grossWeightGrams", p.getGrossWeightGrams());
        m.put("dimensions", p.getDimensions());
        m.put("videoUrl", p.getVideoUrl());
        m.put("makingChargeType", p.getMakingChargeType().name());
        m.put("makingChargeValue", p.getMakingChargeValue());
        m.put("wastagePercent", p.getWastagePercent());
        m.put("otherCharges", p.getOtherCharges());
        m.put("marginPercent", p.getMarginPercent());
        m.put("taxPercent", p.getTaxPercent());
        m.put("seoTitle", p.getSeoTitle());
        m.put("seoDescription", p.getSeoDescription());
        if (p.getCollection() != null) {
            m.put("collection", Map.of("id", p.getCollection().getId(), "name", p.getCollection().getName(), "slug", p.getCollection().getSlug()));
        }
        List<ProductVariant> variants = productVariantRepository.findByProductId(p.getId());
        m.put("variants", variants.stream().filter(v -> Boolean.TRUE.equals(v.getActive())).map(v -> {
            int av = inventoryItemRepository.findByProductIdAndVariantId(p.getId(), v.getId())
                    .map(InventoryItem::getAvailableQty).orElse(0);
            Map<String, Object> vm = new LinkedHashMap<>();
            vm.put("id", v.getId());
            vm.put("sku", v.getVariantSku());
            vm.put("label", v.getLabel());
            vm.put("sizeValue", v.getSizeValue());
            vm.put("weightDeltaGrams", v.getWeightDeltaGrams());
            vm.put("priceDelta", v.getPriceDelta());
            vm.put("availableStock", av);
            vm.put("price", pricingService.calculate(p, v, ws, wsp, rate));
            return vm;
        }).toList());

        List<Review> reviews = reviewRepository.findByProductIdAndApprovedTrueOrderByCreatedAtDesc(p.getId());
        m.put("reviews", reviews.stream().map(r -> Map.of(
                "id", r.getId(), "authorName", r.getAuthorName(), "rating", r.getRating(),
                "title", r.getTitle() == null ? "" : r.getTitle(), "comment", r.getComment(),
                "verifiedPurchase", r.getVerifiedPurchase(), "createdAt", r.getCreatedAt()
        )).toList());
        double avg = reviews.isEmpty() ? 0.0 : reviews.stream().mapToInt(Review::getRating).average().orElse(0.0);
        m.put("averageRating", Math.round(avg * 10.0) / 10.0);
        m.put("reviewCount", reviews.size());
        return m;
    }

    public int computeTotalAvailable(Product p) {
        List<InventoryItem> items = inventoryItemRepository.findByProductId(p.getId());
        if (items.isEmpty()) return 0;
        List<InventoryItem> variantItems = items.stream().filter(i -> i.getVariant() != null).toList();
        if (!variantItems.isEmpty()) {
            return variantItems.stream().mapToInt(InventoryItem::getAvailableQty).sum();
        }
        return items.stream().mapToInt(InventoryItem::getAvailableQty).sum();
    }

    public Map<String, Object> toOrderDto(Order o, boolean includeInternal) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("orderNumber", o.getOrderNumber());
        m.put("invoiceNumber", o.getInvoiceNumber());
        m.put("customerName", o.getUser().getFullName());
        m.put("customerEmail", o.getUser().getEmail());
        m.put("orderType", o.getOrderType().name());
        m.put("paymentMethod", o.getPaymentMethod().name());
        m.put("status", o.getStatus().name());
        m.put("paymentStatus", o.getPaymentStatus().name());
        m.put("currency", o.getCurrency());
        m.put("silverRate999Snapshot", o.getSilverRate999Snapshot());
        m.put("subtotalAmount", o.getSubtotalAmount());
        m.put("discountAmount", o.getDiscountAmount());
        m.put("couponCode", o.getCouponCode());
        m.put("taxableAmount", o.getTaxableAmount());
        m.put("taxAmount", o.getTaxAmount());
        m.put("shippingAmount", o.getShippingAmount());
        m.put("totalAmount", o.getTotalAmount());
        m.put("refundedAmount", o.getRefundedAmount());
        m.put("isDemo", o.getIsDemo());
        m.put("createdAt", o.getCreatedAt());
        m.put("updatedAt", o.getUpdatedAt());
        m.put("reservationExpiresAt", o.getReservationExpiresAt());
        m.put("customerNotes", o.getCustomerNotes());
        m.put("shippingAddress", Map.of(
                "name", o.getShippingName(),
                "phone", o.getShippingPhone(),
                "line1", o.getShippingLine1(),
                "line2", o.getShippingLine2() == null ? "" : o.getShippingLine2(),
                "city", o.getShippingCity(),
                "state", o.getShippingState(),
                "pincode", o.getShippingPincode(),
                "country", o.getShippingCountry()
        ));
        m.put("items", o.getItems().stream().map(oi -> {
            Map<String, Object> im = new LinkedHashMap<>();
            im.put("id", oi.getId());
            im.put("productId", oi.getProduct().getId());
            im.put("sku", oi.getSkuSnapshot());
            im.put("productName", oi.getProductNameSnapshot());
            im.put("variantLabel", oi.getVariantLabelSnapshot());
            im.put("purityLabel", oi.getPurityLabelSnapshot());
            im.put("fineness", oi.getFinenessSnapshot());
            im.put("hallmark", oi.getHallmarkSnapshot());
            im.put("huid", oi.getHuidSnapshot());
            im.put("netWeightGrams", oi.getNetWeightGramsSnapshot());
            im.put("rate999Snapshot", oi.getRate999Snapshot());
            im.put("metalCost", oi.getMetalCostSnapshot());
            im.put("makingCharge", oi.getMakingChargeSnapshot());
            im.put("wastageCharge", oi.getWastageChargeSnapshot());
            im.put("otherCharge", oi.getOtherChargeSnapshot());
            im.put("marginAmount", oi.getMarginAmountSnapshot());
            im.put("taxPercent", oi.getTaxPercentSnapshot());
            im.put("unitTaxable", oi.getUnitTaxableSnapshot());
            im.put("unitTax", oi.getUnitTaxSnapshot());
            im.put("unitFinalPrice", oi.getUnitFinalPriceSnapshot());
            im.put("quantity", oi.getQuantity());
            im.put("lineTotal", oi.getLineTotalSnapshot());
            return im;
        }).toList());

        m.put("history", statusHistoryRepository.findByOrderIdOrderByCreatedAtAsc(o.getId()).stream().map(h -> Map.of(
                "id", h.getId(),
                "fromStatus", h.getFromStatus() == null ? "" : h.getFromStatus(),
                "toStatus", h.getToStatus(),
                "reason", h.getReason() == null ? "" : h.getReason(),
                "changedBy", h.getChangedBy() != null ? h.getChangedBy().getEmail() : "system",
                "createdAt", h.getCreatedAt()
        )).toList());

        m.put("payments", paymentRepository.findByOrderIdOrderByCreatedAtDesc(o.getId()).stream().map(p -> {
            Map<String, Object> pm = new LinkedHashMap<>();
            pm.put("id", p.getId());
            pm.put("provider", p.getProvider().name());
            pm.put("mode", p.getMode().name());
            pm.put("providerOrderId", p.getProviderOrderId());
            pm.put("providerPaymentId", p.getProviderPaymentId());
            pm.put("amount", p.getAmount());
            pm.put("status", p.getStatus().name());
            pm.put("failureReason", p.getFailureReason());
            pm.put("verifiedAt", p.getVerifiedAt());
            pm.put("createdAt", p.getCreatedAt());
            return pm;
        }).toList());

        m.put("refunds", refundRepository.findByOrderIdOrderByCreatedAtDesc(o.getId()).stream().map(r -> {
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("id", r.getId());
            rm.put("providerRefundId", r.getProviderRefundId());
            rm.put("mode", r.getMode().name());
            rm.put("amount", r.getAmount());
            rm.put("reason", r.getReason());
            rm.put("status", r.getStatus().name());
            rm.put("createdAt", r.getCreatedAt());
            return rm;
        }).toList());

        m.put("shipments", shipmentRepository.findByOrderIdOrderByCreatedAtDesc(o.getId()).stream().map(s -> {
            Map<String, Object> sm = new LinkedHashMap<>();
            sm.put("id", s.getId());
            sm.put("provider", s.getProvider());
            sm.put("mode", s.getMode().name());
            sm.put("shiprocketOrderId", s.getShiprocketOrderId());
            sm.put("shiprocketShipmentId", s.getShiprocketShipmentId());
            sm.put("awbCode", s.getAwbCode());
            sm.put("courierName", s.getCourierName());
            sm.put("status", s.getStatus());
            sm.put("labelUrl", s.getLabelUrl());
            sm.put("manifestUrl", s.getManifestUrl());
            sm.put("pickupScheduledAt", s.getPickupScheduledAt());
            sm.put("pickupToken", s.getPickupToken());
            sm.put("trackingUrl", s.getTrackingUrl());
            sm.put("isRto", s.getIsRto());
            sm.put("events", shipmentEventRepository.findByShipmentIdOrderByEventTimeDesc(s.getId()).stream().map(e -> Map.of(
                    "id", e.getId(), "status", e.getStatus(), "location", e.getLocation() == null ? "" : e.getLocation(),
                    "activity", e.getActivity() == null ? "" : e.getActivity(), "eventTime", e.getEventTime()
            )).toList());
            return sm;
        }).toList());
        return m;
    }

    public Map<String, Object> toShipmentDto(Shipment s) {
        Map<String, Object> sm = new LinkedHashMap<>();
        sm.put("id", s.getId());
        sm.put("orderId", s.getOrder().getId());
        sm.put("orderNumber", s.getOrder().getOrderNumber());
        sm.put("provider", s.getProvider());
        sm.put("mode", s.getMode().name());
        sm.put("shiprocketOrderId", s.getShiprocketOrderId());
        sm.put("shiprocketShipmentId", s.getShiprocketShipmentId());
        sm.put("awbCode", s.getAwbCode());
        sm.put("courierId", s.getCourierId());
        sm.put("courierName", s.getCourierName());
        sm.put("shippingRate", s.getShippingRate());
        sm.put("status", s.getStatus());
        sm.put("labelUrl", s.getLabelUrl());
        sm.put("manifestUrl", s.getManifestUrl());
        sm.put("pickupScheduledAt", s.getPickupScheduledAt());
        sm.put("pickupToken", s.getPickupToken());
        sm.put("trackingUrl", s.getTrackingUrl());
        sm.put("weightKg", s.getWeightKg());
        sm.put("isRto", s.getIsRto());
        sm.put("createdAt", s.getCreatedAt());
        sm.put("events", shipmentEventRepository.findByShipmentIdOrderByEventTimeDesc(s.getId()).stream().map(e -> Map.of(
                "id", e.getId(), "status", e.getStatus(), "location", e.getLocation() == null ? "" : e.getLocation(),
                "activity", e.getActivity() == null ? "" : e.getActivity(), "eventTime", e.getEventTime()
        )).toList());
        return sm;
    }

    public Map<String, Object> toPaymentDto(Payment p) {
        Map<String, Object> pm = new LinkedHashMap<>();
        pm.put("id", p.getId());
        pm.put("orderId", p.getOrder().getId());
        pm.put("orderNumber", p.getOrder().getOrderNumber());
        pm.put("provider", p.getProvider().name());
        pm.put("mode", p.getMode().name());
        pm.put("providerOrderId", p.getProviderOrderId());
        pm.put("providerPaymentId", p.getProviderPaymentId());
        pm.put("amount", p.getAmount());
        pm.put("currency", p.getCurrency());
        pm.put("status", p.getStatus().name());
        pm.put("failureReason", p.getFailureReason());
        pm.put("verifiedAt", p.getVerifiedAt());
        pm.put("createdAt", p.getCreatedAt());
        return pm;
    }

    public Map<String, Object> toRefundDto(Refund r) {
        Map<String, Object> rm = new LinkedHashMap<>();
        rm.put("id", r.getId());
        rm.put("orderId", r.getOrder().getId());
        rm.put("orderNumber", r.getOrder().getOrderNumber());
        rm.put("providerRefundId", r.getProviderRefundId());
        rm.put("mode", r.getMode().name());
        rm.put("amount", r.getAmount());
        rm.put("reason", r.getReason());
        rm.put("status", r.getStatus().name());
        rm.put("createdAt", r.getCreatedAt());
        return rm;
    }

    public Map<String, Object> toWholesaleDto(WholesaleProfile ws) {
        Map<String, Object> wm = new LinkedHashMap<>();
        wm.put("id", ws.getId());
        wm.put("businessName", ws.getBusinessName());
        wm.put("contactName", ws.getContactName());
        wm.put("email", ws.getEmail());
        wm.put("phone", ws.getPhone());
        wm.put("gstin", ws.getGstin());
        wm.put("pan", ws.getPan());
        wm.put("city", ws.getCity());
        wm.put("state", ws.getState());
        wm.put("pincode", ws.getPincode());
        wm.put("status", ws.getStatus().name());
        wm.put("discountPercent", ws.getDiscountPercent());
        wm.put("minOrderQuantity", ws.getMinOrderQuantity());
        wm.put("reviewNotes", ws.getReviewNotes());
        wm.put("createdAt", ws.getCreatedAt());
        return wm;
    }

    public Map<String, Object> toSilverRateDto(SilverRate r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("ratePerGram999", r.getRatePerGram999());
        m.put("source", r.getSource());
        m.put("notes", r.getNotes());
        m.put("isDemo", r.getIsDemo());
        m.put("active", r.getActive());
        m.put("effectiveFrom", r.getEffectiveFrom());
        return m;
    }
}
