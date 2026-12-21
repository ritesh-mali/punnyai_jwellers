package com.punnyai.jewelers.controller;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.common.SlugUtil;
import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import com.punnyai.jewelers.security.UserPrincipal;
import com.punnyai.jewelers.service.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminController {
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final CollectionRepository collectionRepository;
    private final PurityRepository purityRepository;
    private final SilverRateRepository silverRateRepository;
    private final ProductRepository productRepository;
    private final ProductMediaRepository productMediaRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final InventoryMovementRepository movementRepository;
    private final CouponRepository couponRepository;
    private final OrderRepository orderRepository;
    private final OrderStatusHistoryRepository statusHistoryRepository;
    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ShipmentRepository shipmentRepository;
    private final ReviewRepository reviewRepository;
    private final TestimonialRepository testimonialRepository;
    private final ContentBlockRepository contentBlockRepository;
    private final WholesaleProfileRepository wholesaleProfileRepository;
    private final WholesaleDocumentRepository wholesaleDocumentRepository;
    private final ContactEnquiryRepository contactEnquiryRepository;
    private final NotificationRepository notificationRepository;
    private final StoreSettingRepository storeSettingRepository;
    private final AuditLogRepository auditLogRepository;
    private final PricingService pricingService;
    private final InventoryService inventoryService;
    private final RazorpayService razorpayService;
    private final ShiprocketService shiprocketService;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ReportService reportService;
    private final DemoDataSeeder demoDataSeeder;
    private final AuditService auditService;
    private final ViewMapper viewMapper;
    private final AppProperties appProperties;

    private User actor(UserPrincipal p) { return userRepository.findById(p.getId()).orElseThrow(); }

    // ---------- DASHBOARD ----------
    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        List<Order> allOrders = orderRepository.findAllByOrderByCreatedAtDesc();
        BigDecimal totalSales = allOrders.stream()
                .filter(o -> o.getStatus() != Order.Status.CANCELLED && o.getStatus() != Order.Status.PAYMENT_FAILED && o.getStatus() != Order.Status.REFUNDED)
                .map(Order::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        long pendingOrders = allOrders.stream().filter(o -> o.getStatus() == Order.Status.PENDING_PAYMENT || o.getStatus() == Order.Status.CONFIRMED || o.getStatus() == Order.Status.PROCESSING).count();
        long lowStock = inventoryItemRepository.findAll().stream()
                .filter(i -> i.getAvailableQty() <= i.getProduct().getLowStockThreshold()).count();
        SilverRate rate = pricingService.getCurrentRateOrNull();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalSales", totalSales);
        out.put("totalOrders", allOrders.size());
        out.put("pendingOrders", pendingOrders);
        out.put("flaggedForRefund", orderRepository.countByStatus(Order.Status.FLAGGED_FOR_REFUND));
        out.put("totalCustomers", userRepository.countByRole(User.Role.CUSTOMER));
        out.put("wholesaleCustomers", userRepository.countByRole(User.Role.WHOLESALE_CUSTOMER));
        out.put("pendingWholesale", wholesaleProfileRepository.countByStatus(WholesaleProfile.Status.PENDING));
        out.put("activeProducts", productRepository.countByStatus(Product.Status.ACTIVE));
        out.put("demoProductCount", productRepository.countByIsDemoTrue());
        out.put("lowStockCount", lowStock);
        out.put("totalPayments", paymentRepository.count());
        out.put("currentRate999", rate != null ? rate.getRatePerGram999() : null);
        out.put("rateIsDemo", rate != null && Boolean.TRUE.equals(rate.getIsDemo()));
        out.put("razorpayMode", appProperties.getRazorpay().isLiveConfigured() ? "LIVE/TEST" : "SIMULATED");
        out.put("shiprocketMode", appProperties.getShiprocket().isLiveConfigured() ? "LIVE" : "SIMULATED");
        out.put("whatsappMode", appProperties.getWhatsapp().isLiveConfigured() ? "LIVE" : "SIMULATED");
        out.put("recentOrders", allOrders.stream().limit(8).map(o -> Map.of(
                "orderNumber", o.getOrderNumber(), "customer", o.getUser().getFullName(),
                "total", o.getTotalAmount(), "status", o.getStatus().name(),
                "paymentStatus", o.getPaymentStatus().name(), "createdAt", o.getCreatedAt(), "isDemo", o.getIsDemo()
        )).toList());
        return out;
    }

    // ---------- SILVER RATES ----------
    public record RateReq(@NotNull BigDecimal ratePerGram999, String notes, String source) {}

    @GetMapping("/rates")
    public List<Map<String, Object>> rates() {
        return silverRateRepository.findAllByOrderByEffectiveFromDescIdDesc().stream()
                .map(viewMapper::toSilverRateDto).toList();
    }

    @PostMapping("/rates")
    @Transactional
    public Map<String, Object> addRate(@AuthenticationPrincipal UserPrincipal p, @Valid @RequestBody RateReq req) {
        if (req.ratePerGram999().compareTo(BigDecimal.ZERO) <= 0) throw ApiException.badRequest("Silver rate must be positive.");
        User u = actor(p);
        silverRateRepository.findAll().forEach(r -> { if (Boolean.TRUE.equals(r.getActive())) { r.setActive(false); silverRateRepository.save(r); }});
        SilverRate next = silverRateRepository.save(SilverRate.builder()
                .ratePerGram999(req.ratePerGram999())
                .source(req.source() == null || req.source().isBlank() ? "MANUAL" : req.source())
                .notes(req.notes())
                .isDemo(false)
                .active(true)
                .effectiveFrom(Instant.now())
                .createdBy(u)
                .build());
        auditService.log(u, "SILVER_RATE_UPDATED", "SILVER_RATE", String.valueOf(next.getId()), "999 rate INR " + next.getRatePerGram999());
        return viewMapper.toSilverRateDto(next);
    }

    // ---------- PURITIES ----------
    public record PurityReq(@NotBlank String code, @NotBlank String label, @NotNull Integer fineness, String description) {}

    @GetMapping("/purities")
    public List<Purity> listPurities() { return purityRepository.findAll(); }

    @PostMapping("/purities")
    @Transactional
    public Purity createPurity(@AuthenticationPrincipal UserPrincipal p, @Valid @RequestBody PurityReq req) {
        if (req.fineness() < 1 || req.fineness() > 1000) throw ApiException.badRequest("Fineness must be between 1 and 1000.");
        Purity purity = purityRepository.save(Purity.builder()
                .code(req.code().trim()).label(req.label().trim()).fineness(req.fineness()).description(req.description()).active(true).build());
        auditService.log(actor(p), "PURITY_CREATED", "PURITY", String.valueOf(purity.getId()), purity.getLabel());
        return purity;
    }

    // ---------- CATEGORIES ----------
    public record CategoryReq(@NotBlank String name, String slug, String description, String imageUrl, Integer displayOrder, Boolean active) {}

    @GetMapping("/categories")
    public List<Category> listCategories() { return categoryRepository.findAllByOrderByDisplayOrderAscNameAsc(); }

    @PostMapping("/categories")
    @Transactional
    public Category createCategory(@AuthenticationPrincipal UserPrincipal p, @Valid @RequestBody CategoryReq req) {
        String slug = (req.slug() == null || req.slug().isBlank()) ? SlugUtil.toSlug(req.name()) : SlugUtil.toSlug(req.slug());
        return categoryRepository.save(Category.builder()
                .name(req.name()).slug(slug).description(req.description()).imageUrl(req.imageUrl())
                .displayOrder(req.displayOrder() == null ? 0 : req.displayOrder())
                .active(req.active() == null || req.active()).isDemo(false).build());
    }

    @PutMapping("/categories/{id}")
    @Transactional
    public Category updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryReq req) {
        Category c = categoryRepository.findById(id).orElseThrow(() -> ApiException.notFound("Category not found."));
        c.setName(req.name()); c.setDescription(req.description()); c.setImageUrl(req.imageUrl());
        if (req.displayOrder() != null) c.setDisplayOrder(req.displayOrder());
        if (req.active() != null) c.setActive(req.active());
        return categoryRepository.save(c);
    }

    // ---------- PRODUCTS (Archive, never hard delete) ----------
    public record ProductReq(
            @NotBlank String sku, @NotBlank String name, @NotNull Long categoryId, Long collectionId,
            String shortDescription, String description, @NotNull Long purityId, @NotBlank String hallmark,
            String huid, Boolean huidVerified, @NotNull BigDecimal netWeightGrams, BigDecimal grossWeightGrams,
            String dimensions, String modelType, String glbUrl, String videoUrl,
            String makingChargeType, BigDecimal makingChargeValue, BigDecimal wastagePercent, BigDecimal otherCharges,
            BigDecimal marginPercent, BigDecimal taxPercent, Boolean wholesaleEnabled, Integer wholesaleMoq,
            String wholesaleMakingChargeType, BigDecimal wholesaleMakingChargeValue, BigDecimal wholesaleWastagePercent,
            BigDecimal wholesaleOtherCharges, BigDecimal wholesaleMarginPercent,
            Boolean featured, Boolean bestseller, Boolean isNewArrival, Boolean onSale, BigDecimal saleDiscountPercent,
            Integer lowStockThreshold, String status, Integer initialFinishedStock
    ) {}

    @GetMapping("/products")
    public List<Map<String, Object>> listProducts(@AuthenticationPrincipal UserPrincipal p) {
        SilverRate rate = pricingService.getCurrentRateOrNull();
        return productRepository.findAll().stream().map(prod -> viewMapper.toProductCard(prod, null, rate)).toList();
    }

    @PostMapping("/products")
    @Transactional
    public Map<String, Object> createProduct(@AuthenticationPrincipal UserPrincipal p, @Valid @RequestBody ProductReq req) {
        Category cat = categoryRepository.findById(req.categoryId()).orElseThrow(() -> ApiException.badRequest("Invalid category."));
        Purity purity = purityRepository.findById(req.purityId()).orElseThrow(() -> ApiException.badRequest("Invalid purity."));
        CollectionEntity col = req.collectionId() != null ? collectionRepository.findById(req.collectionId()).orElse(null) : null;
        String slug = SlugUtil.toSlug(req.sku() + "-" + req.name());

        Product prod = Product.builder()
                .sku(req.sku().trim()).name(req.name().trim()).slug(slug)
                .category(cat).collection(col).purity(purity).hallmark(req.hallmark().trim())
                .huid(req.huid()).huidVerified(Boolean.TRUE.equals(req.huidVerified()))
                .shortDescription(req.shortDescription()).description(req.description())
                .netWeightGrams(req.netWeightGrams()).grossWeightGrams(req.grossWeightGrams())
                .dimensions(req.dimensions()).modelType(req.modelType()).glbUrl(req.glbUrl()).videoUrl(req.videoUrl())
                .makingChargeType(parseChargeType(req.makingChargeType()))
                .makingChargeValue(nz(req.makingChargeValue())).wastagePercent(nz(req.wastagePercent()))
                .otherCharges(nz(req.otherCharges())).marginPercent(nz(req.marginPercent()))
                .taxPercent(req.taxPercent() == null ? new BigDecimal("3.00") : req.taxPercent())
                .wholesaleEnabled(req.wholesaleEnabled() == null || req.wholesaleEnabled())
                .wholesaleMoq(req.wholesaleMoq() == null ? 5 : req.wholesaleMoq())
                .wholesaleMakingChargeType(parseChargeType(req.wholesaleMakingChargeType()))
                .wholesaleMakingChargeValue(nz(req.wholesaleMakingChargeValue()))
                .wholesaleWastagePercent(nz(req.wholesaleWastagePercent()))
                .wholesaleOtherCharges(nz(req.wholesaleOtherCharges()))
                .wholesaleMarginPercent(nz(req.wholesaleMarginPercent()))
                .featured(Boolean.TRUE.equals(req.featured())).bestseller(Boolean.TRUE.equals(req.bestseller()))
                .isNewArrival(Boolean.TRUE.equals(req.isNewArrival())).onSale(Boolean.TRUE.equals(req.onSale()))
                .saleDiscountPercent(nz(req.saleDiscountPercent()))
                .lowStockThreshold(req.lowStockThreshold() == null ? 3 : req.lowStockThreshold())
                .status(req.status() == null ? Product.Status.ACTIVE : Product.Status.valueOf(req.status()))
                .isDemo(false).build();
        prod = productRepository.save(prod);
        inventoryItemRepository.save(InventoryItem.builder()
                .product(prod).finishedQty(req.initialFinishedStock() == null ? 0 : req.initialFinishedStock()).build());
        auditService.log(actor(p), "PRODUCT_CREATED", "PRODUCT", prod.getSku(), prod.getName());
        return viewMapper.toProductDetail(prod, null, pricingService.getCurrentRateOrNull());
    }

    @PostMapping("/products/{id}/archive")
    @Transactional
    public Map<String, Object> archiveProduct(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id) {
        Product prod = productRepository.findById(id).orElseThrow(() -> ApiException.notFound("Product not found."));
        prod.setStatus(Product.Status.ARCHIVED);
        productRepository.save(prod);
        auditService.log(actor(p), "PRODUCT_ARCHIVED", "PRODUCT", prod.getSku(), "Archived (not hard-deleted)");
        return Map.of("id", id, "status", "ARCHIVED");
    }

    @PostMapping("/products/{id}/media")
    @Transactional
    public Map<String, Object> uploadProductMedia(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id,
                                                  @RequestParam("mediaType") String mediaType,
                                                  @RequestParam(value = "isPrimary", defaultValue = "false") boolean isPrimary,
                                                  @RequestParam("file") MultipartFile file) {
        Product prod = productRepository.findById(id).orElseThrow(() -> ApiException.notFound("Product not found."));
        FileStorageService.StoredFile stored = fileStorageService.store(file, "products");
        ProductMedia.MediaType mt = ProductMedia.MediaType.valueOf(mediaType.toUpperCase());
        if (mt == ProductMedia.MediaType.MODEL_GLB) { prod.setGlbUrl(stored.url()); productRepository.save(prod); }
        if (mt == ProductMedia.MediaType.VIDEO) { prod.setVideoUrl(stored.url()); productRepository.save(prod); }
        ProductMedia pm = productMediaRepository.save(ProductMedia.builder()
                .product(prod).mediaType(mt).url(stored.url()).altText(prod.getName()).isPrimary(isPrimary).build());
        return Map.of("id", pm.getId(), "url", pm.getUrl(), "mediaType", pm.getMediaType().name());
    }

    @PostMapping("/demo/remove")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Map<String, Object> removeDemoData(@AuthenticationPrincipal UserPrincipal p) {
        int removed = demoDataSeeder.removeAllDemoData();
        auditService.log(actor(p), "DEMO_DATA_REMOVED", "SYSTEM", "demo", "Processed " + removed + " demo products");
        return Map.of("processedProducts", removed, "message", "DEMO products removed or archived (if referenced by orders).");
    }

    // ---------- INVENTORY ----------
    public record AdjustReq(@NotNull InventoryMovement.Bucket bucket, @NotNull Integer delta,
                            @NotNull InventoryMovement.MovementType type, String notes) {}

    @GetMapping("/inventory")
    public Map<String, Object> inventory() {
        List<Map<String, Object>> items = inventoryItemRepository.findAll().stream().map(i -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", i.getId());
            m.put("productId", i.getProduct().getId());
            m.put("sku", i.getVariant() != null ? i.getVariant().getVariantSku() : i.getProduct().getSku());
            m.put("productName", i.getProduct().getName());
            m.put("variantLabel", i.getVariant() != null ? i.getVariant().getLabel() : "Base");
            m.put("rawQty", i.getRawQty());
            m.put("wipQty", i.getWipQty());
            m.put("finishedQty", i.getFinishedQty());
            m.put("damagedQty", i.getDamagedQty());
            m.put("reservedQty", i.getReservedQty());
            m.put("availableQty", i.getAvailableQty());
            m.put("lowStockThreshold", i.getProduct().getLowStockThreshold());
            m.put("lowStock", i.getAvailableQty() <= i.getProduct().getLowStockThreshold());
            return m;
        }).toList();
        return Map.of("items", items, "movements", movementRepository.findTop200ByOrderByCreatedAtDesc().stream().map(mv -> Map.of(
                "id", mv.getId(), "bucket", mv.getBucket().name(), "type", mv.getMovementType().name(),
                "delta", mv.getQuantityDelta(), "ref", mv.getReferenceType() == null ? "" : mv.getReferenceType() + " " + mv.getReferenceId(),
                "notes", mv.getNotes() == null ? "" : mv.getNotes(), "createdAt", mv.getCreatedAt()
        )).toList());
    }

    @PostMapping("/inventory/{itemId}/adjust")
    @Transactional
    public Map<String, Object> adjustInventory(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long itemId, @Valid @RequestBody AdjustReq req) {
        InventoryItem item = inventoryService.adjustBucket(itemId, req.bucket(), req.delta(), req.type(), req.notes(), actor(p));
        auditService.log(actor(p), "INVENTORY_ADJUSTED", "INVENTORY", String.valueOf(itemId), req.bucket() + " " + req.delta());
        return Map.of("id", item.getId(), "availableQty", item.getAvailableQty(), "finishedQty", item.getFinishedQty());
    }

    // ---------- ORDERS, REFUNDS & SHIPMENTS ----------
    @GetMapping("/orders")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> orders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream().map(o -> viewMapper.toOrderDto(o, true)).toList();
    }

    @GetMapping("/orders/{orderNumber}")
    @Transactional(readOnly = true)
    public Map<String, Object> orderDetail(@PathVariable String orderNumber) {
        return viewMapper.toOrderDto(orderRepository.findByOrderNumber(orderNumber).orElseThrow(() -> ApiException.notFound("Order not found.")), true);
    }

    public record StatusReq(@NotNull Order.Status status, String reason) {}

    @PostMapping("/orders/{orderNumber}/status")
    @Transactional
    public Map<String, Object> updateOrderStatus(@AuthenticationPrincipal UserPrincipal p, @PathVariable String orderNumber, @Valid @RequestBody StatusReq req) {
        Order o = orderRepository.findByOrderNumber(orderNumber).orElseThrow(() -> ApiException.notFound("Order not found."));
        Order.Status prev = o.getStatus();
        OrderStateMachine.assertCanTransition(prev, req.status());
        User u = actor(p);
        o.setStatus(req.status());
        if (req.status() == Order.Status.DELIVERED && o.getPaymentMethod() == Order.PaymentMethod.COD) {
            o.setPaymentStatus(Order.PaymentStatus.COD_COLLECTED);
        }
        orderRepository.save(o);
        statusHistoryRepository.save(OrderStatusHistory.builder()
                .order(o).fromStatus(prev.name()).toStatus(req.status().name()).reason(req.reason()).changedBy(u).build());
        auditService.log(u, "ORDER_STATUS_CHANGED", "ORDER", o.getOrderNumber(), prev + " -> " + req.status());
        notificationService.notifyAllChannels("ORD_STS:" + o.getId() + ":" + req.status() + ":" + System.currentTimeMillis(),
                o.getUser(), "ORDER_STATUS", "Order " + o.getOrderNumber() + " updated: " + req.status(),
                "Your order " + o.getOrderNumber() + " status is now " + req.status() + (req.reason() != null ? ". Note: " + req.reason() : "."));
        return viewMapper.toOrderDto(o, true);
    }

    public record RefundReq(BigDecimal amount, String reason) {}

    @PostMapping("/orders/{orderId}/refund")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Map<String, Object> refundOrder(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long orderId, @RequestBody RefundReq req) {
        return viewMapper.toRefundDto(razorpayService.createRefund(orderId, req.amount(), req.reason(), actor(p)));
    }

    public record CreateShipmentReq(String courierId, String courierName, BigDecimal weightKg) {}

    @PostMapping("/orders/{orderId}/shipments")
    @Transactional
    public Map<String, Object> createShipment(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long orderId, @RequestBody(required = false) CreateShipmentReq req) {
        return viewMapper.toShipmentDto(shiprocketService.createShipment(orderId, req != null ? req.courierId() : null,
                req != null ? req.courierName() : null, req != null ? req.weightKg() : null, actor(p)));
    }

    @PostMapping("/shipments/{shipmentId}/awb")
    @Transactional
    public Map<String, Object> assignAwb(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long shipmentId, @RequestBody(required = false) Map<String, String> body) {
        return viewMapper.toShipmentDto(shiprocketService.assignAwb(shipmentId, body != null ? body.get("courierId") : null, actor(p)));
    }

    @PostMapping("/shipments/{shipmentId}/label")
    @Transactional
    public Map<String, Object> genLabel(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long shipmentId) {
        return viewMapper.toShipmentDto(shiprocketService.generateLabel(shipmentId, actor(p)));
    }

    @PostMapping("/shipments/{shipmentId}/manifest")
    @Transactional
    public Map<String, Object> genManifest(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long shipmentId) {
        return viewMapper.toShipmentDto(shiprocketService.generateManifest(shipmentId, actor(p)));
    }

    @PostMapping("/shipments/{shipmentId}/pickup")
    @Transactional
    public Map<String, Object> pickup(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long shipmentId) {
        return viewMapper.toShipmentDto(shiprocketService.schedulePickup(shipmentId, actor(p)));
    }

    @PostMapping("/shipments/{shipmentId}/cancel")
    @Transactional
    public Map<String, Object> cancelShipment(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long shipmentId) {
        return viewMapper.toShipmentDto(shiprocketService.cancelShipment(shipmentId, actor(p)));
    }

    @PostMapping("/shipments/{shipmentId}/rto")
    @Transactional
    public Map<String, Object> rtoShipment(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long shipmentId) {
        return viewMapper.toShipmentDto(shiprocketService.markRto(shipmentId, actor(p)));
    }

    @GetMapping(value = "/shipments/{shipmentId}/simulated-label", produces = MediaType.TEXT_HTML_VALUE)
    public String simLabel(@PathVariable Long shipmentId) {
        Shipment s = shipmentRepository.findById(shipmentId).orElseThrow();
        return "<html><body style='font-family:monospace;padding:24px;border:2px dashed #6E1F35;max-width:420px'>"
                + "<h2 style='color:#6E1F35'>SIMULATED SHIPPING LABEL</h2><p>Order: " + s.getOrder().getOrderNumber()
                + "<br>AWB: " + s.getAwbCode() + "<br>Courier: " + s.getCourierName()
                + "<br>To: " + s.getOrder().getShippingName() + ", " + s.getOrder().getShippingCity() + " - " + s.getOrder().getShippingPincode()
                + "</p><p><small>Not valid for real courier dispatch.</small></p></body></html>";
    }

    @GetMapping(value = "/shipments/{shipmentId}/simulated-manifest", produces = MediaType.TEXT_HTML_VALUE)
    public String simManifest(@PathVariable Long shipmentId) {
        Shipment s = shipmentRepository.findById(shipmentId).orElseThrow();
        return "<html><body style='font-family:monospace;padding:24px;border:2px dashed #0E3B34;max-width:520px'>"
                + "<h2 style='color:#0E3B34'>SIMULATED PICKUP MANIFEST</h2><p>Shipment ID: " + s.getShiprocketShipmentId()
                + "<br>Order: " + s.getOrder().getOrderNumber() + "<br>AWB: " + s.getAwbCode()
                + "<br>Weight: " + s.getWeightKg() + " kg</p></body></html>";
    }

    @GetMapping("/payments")
    public List<Map<String, Object>> payments() {
        return paymentRepository.findAllByOrderByCreatedAtDesc().stream().map(viewMapper::toPaymentDto).toList();
    }

    @GetMapping("/refunds")
    public List<Map<String, Object>> refunds() {
        return refundRepository.findAllByOrderByCreatedAtDesc().stream().map(viewMapper::toRefundDto).toList();
    }

    // ---------- COUPONS ----------
    @GetMapping("/coupons")
    public List<Coupon> coupons() { return couponRepository.findAll(); }

    @PostMapping("/coupons")
    @Transactional
    public Coupon createCoupon(@AuthenticationPrincipal UserPrincipal p, @RequestBody Coupon c) {
        c.setCode(c.getCode().trim().toUpperCase());
        return couponRepository.save(c);
    }

    @PutMapping("/coupons/{id}/toggle")
    @Transactional
    public Coupon toggleCoupon(@PathVariable Long id) {
        Coupon c = couponRepository.findById(id).orElseThrow();
        c.setActive(!Boolean.TRUE.equals(c.getActive()));
        return couponRepository.save(c);
    }

    // ---------- WHOLESALE ----------
    @GetMapping("/wholesale")
    public List<Map<String, Object>> wholesaleList() {
        return wholesaleProfileRepository.findAllByOrderByCreatedAtDesc().stream().map(ws -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("profile", viewMapper.toWholesaleDto(ws));
            m.put("documents", wholesaleDocumentRepository.findByWholesaleProfileId(ws.getId()).stream().map(d -> Map.of(
                    "id", d.getId(), "docType", d.getDocType(), "fileName", d.getFileName(), "fileUrl", d.getFileUrl()
            )).toList());
            return m;
        }).toList();
    }

    public record WholesaleDecisionReq(@NotNull WholesaleProfile.Status status, BigDecimal discountPercent, Integer minOrderQuantity, String reviewNotes) {}

    @PostMapping("/wholesale/{id}/review")
    @Transactional
    public Map<String, Object> reviewWholesale(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id, @Valid @RequestBody WholesaleDecisionReq req) {
        WholesaleProfile ws = wholesaleProfileRepository.findById(id).orElseThrow(() -> ApiException.notFound("Wholesale profile not found."));
        User admin = actor(p);
        ws.setStatus(req.status());
        if (req.discountPercent() != null) ws.setDiscountPercent(req.discountPercent());
        if (req.minOrderQuantity() != null) ws.setMinOrderQuantity(req.minOrderQuantity());
        ws.setReviewNotes(req.reviewNotes());
        ws.setReviewedBy(admin);
        ws.setReviewedAt(Instant.now());
        if (ws.getUser() != null && req.status() == WholesaleProfile.Status.APPROVED) {
            User u = ws.getUser();
            u.setRole(User.Role.WHOLESALE_CUSTOMER);
            userRepository.save(u);
        }
        wholesaleProfileRepository.save(ws);
        auditService.log(admin, "WHOLESALE_REVIEWED", "WHOLESALE", String.valueOf(ws.getId()), "status=" + req.status());
        if (ws.getUser() != null) {
            notificationService.notifyAllChannels("WS_REV:" + ws.getId() + ":" + req.status(), ws.getUser(), "WHOLESALE_DECISION",
                    "Wholesale application " + req.status(), "Your wholesale application for " + ws.getBusinessName() + " is now " + req.status() + ".");
        }
        return viewMapper.toWholesaleDto(ws);
    }

    // ---------- REVIEWS, TESTIMONIALS, CONTENT, ENQUIRIES ----------
    @GetMapping("/reviews")
    public List<Map<String, Object>> reviews() {
        return reviewRepository.findAllByOrderByCreatedAtDesc().stream().map(r -> Map.<String, Object>of(
                "id", r.getId(), "authorName", r.getAuthorName(), "rating", r.getRating(),
                "title", r.getTitle() == null ? "" : r.getTitle(), "comment", r.getComment(),
                "approved", r.getApproved(), "productName", r.getProduct().getName()
        )).toList();
    }

    @PostMapping("/reviews/{id}/approve")
    @Transactional
    public Map<String, Object> approveReview(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        Review r = reviewRepository.findById(id).orElseThrow();
        r.setApproved(body.getOrDefault("approved", true));
        reviewRepository.save(r);
        return Map.of("id", r.getId(), "approved", r.getApproved());
    }

    @GetMapping("/testimonials")
    public List<Testimonial> testimonials() { return testimonialRepository.findAllByOrderByCreatedAtDesc(); }

    @PostMapping("/testimonials")
    @Transactional
    public Testimonial addTestimonial(@RequestBody Testimonial t) { return testimonialRepository.save(t); }

    @GetMapping("/content")
    public List<ContentBlock> content() { return contentBlockRepository.findAll(); }

    @PutMapping("/content/{key}")
    @Transactional
    public ContentBlock saveContent(@PathVariable String key, @RequestBody Map<String, String> body) {
        ContentBlock b = contentBlockRepository.findByBlockKey(key).orElseGet(() -> ContentBlock.builder().blockKey(key).build());
        b.setTitle(body.get("title")); b.setBody(body.get("body"));
        return contentBlockRepository.save(b);
    }

    @GetMapping("/enquiries")
    public List<ContactEnquiry> enquiries() { return contactEnquiryRepository.findAllByOrderByCreatedAtDesc(); }

    // ---------- USERS, ROLES, SETTINGS, AUDIT, NOTIFICATIONS ----------
    @GetMapping("/users")
    @PreAuthorize("hasRole('ADMIN')")
    public List<Map<String, Object>> users() {
        return userRepository.findAll().stream().map(viewMapper::toUserDto).toList();
    }

    @PutMapping("/users/{id}/role")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public Map<String, Object> updateRole(@AuthenticationPrincipal UserPrincipal p, @PathVariable Long id, @RequestBody Map<String, String> body) {
        User u = userRepository.findById(id).orElseThrow();
        u.setRole(User.Role.valueOf(body.get("role")));
        userRepository.save(u);
        auditService.log(actor(p), "ROLE_CHANGED", "USER", String.valueOf(id), "role=" + u.getRole());
        return viewMapper.toUserDto(u);
    }

    @GetMapping("/settings")
    public List<Map<String, Object>> settings() {
        return storeSettingRepository.findAll().stream().map(s -> Map.<String, Object>of(
                "settingKey", s.getSettingKey(),
                "settingValue", s.getSettingValue(),
                "description", s.getDescription() == null ? "" : s.getDescription()
        )).toList();
    }

    @PutMapping("/settings")
    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public List<Map<String, Object>> updateSettings(@AuthenticationPrincipal UserPrincipal p, @RequestBody Map<String, String> values) {
        User u = actor(p);
        values.forEach((k, v) -> {
            StoreSetting s = storeSettingRepository.findBySettingKey(k).orElseGet(() -> StoreSetting.builder().settingKey(k).build());
            s.setSettingValue(v == null ? "" : v);
            s.setUpdatedBy(u);
            storeSettingRepository.save(s);
        });
        auditService.log(u, "SETTINGS_UPDATED", "SETTINGS", "bulk", String.join(",", values.keySet()));
        return settings();
    }

    @GetMapping("/notifications")
    public List<Map<String, Object>> notifications() {
        return notificationRepository.findTop100ByOrderByCreatedAtDesc().stream().map(n -> Map.<String, Object>of(
                "id", n.getId(), "channel", n.getChannel().name(), "mode", n.getMode().name(),
                "eventType", n.getEventType(), "recipient", n.getRecipient(),
                "subject", n.getSubject() == null ? "" : n.getSubject(),
                "status", n.getStatus().name(), "createdAt", n.getCreatedAt()
        )).toList();
    }

    @GetMapping("/audit-logs")
    public List<AuditLog> auditLogs() { return auditLogRepository.findTop200ByOrderByCreatedAtDesc(); }

    // ---------- REPORTS (CSV & EXCEL) ----------
    @GetMapping("/reports/{type}/export")
    public ResponseEntity<byte[]> exportReport(@PathVariable String type, @RequestParam(defaultValue = "csv") String format) {
        ReportService.ReportTable table = reportService.buildReport(type);
        if ("xlsx".equalsIgnoreCase(format)) {
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=punnyai-" + type + ".xlsx")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(reportService.toXlsx(table));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=punnyai-" + type + ".csv")
                .contentType(MediaType.parseMediaType("text/csv"))
                .body(reportService.toCsv(table));
    }

    private Product.ChargeType parseChargeType(String v) {
        if (v == null || v.isBlank()) return Product.ChargeType.PER_GRAM;
        return Product.ChargeType.valueOf(v.toUpperCase());
    }

    private BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
}
