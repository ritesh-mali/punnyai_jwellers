package com.punnyai.jewelers.controller;

import com.punnyai.jewelers.common.ApiException;
import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import com.punnyai.jewelers.security.UserPrincipal;
import com.punnyai.jewelers.service.*;
import jakarta.persistence.criteria.Predicate;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.*;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class StorefrontController {
    private final CategoryRepository categoryRepository;
    private final CollectionRepository collectionRepository;
    private final PurityRepository purityRepository;
    private final SilverRateRepository silverRateRepository;
    private final ProductRepository productRepository;
    private final TestimonialRepository testimonialRepository;
    private final ContentBlockRepository contentBlockRepository;
    private final StoreSettingRepository storeSettingRepository;
    private final NewsletterSubscriberRepository newsletterRepository;
    private final ContactEnquiryRepository contactRepository;
    private final ReviewRepository reviewRepository;
    private final WholesaleProfileRepository wholesaleProfileRepository;
    private final WholesaleDocumentRepository wholesaleDocumentRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;
    private final ShiprocketService shiprocketService;
    private final FileStorageService fileStorageService;
    private final NotificationService notificationService;
    private final ViewMapper viewMapper;
    private final AppProperties appProperties;

    private User resolveUser(UserPrincipal p) {
        return p == null ? null : userRepository.findById(p.getId()).orElse(null);
    }

    @GetMapping("/storefront/home")
    public Map<String, Object> home(@AuthenticationPrincipal UserPrincipal principal) {
        User viewer = resolveUser(principal);
        SilverRate rate = pricingService.getCurrentRateOrNull();
        List<Product> active = productRepository.findAll((root, q, cb) -> cb.equal(root.get("status"), Product.Status.ACTIVE));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("currentRate", rate == null ? null : Map.of(
                "ratePerGram999", rate.getRatePerGram999(),
                "source", rate.getSource(),
                "isDemo", rate.getIsDemo(),
                "effectiveFrom", rate.getEffectiveFrom()
        ));
        out.put("categories", categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc());
        out.put("collections", collectionRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc());
        out.put("purities", purityRepository.findByActiveTrueOrderByFinenessDesc());
        out.put("featured", active.stream().filter(p -> Boolean.TRUE.equals(p.getFeatured())).limit(8)
                .map(p -> viewMapper.toProductCard(p, viewer, rate)).toList());
        out.put("bestsellers", active.stream().filter(p -> Boolean.TRUE.equals(p.getBestseller())).limit(8)
                .map(p -> viewMapper.toProductCard(p, viewer, rate)).toList());
        out.put("newArrivals", active.stream().filter(p -> Boolean.TRUE.equals(p.getIsNewArrival())).limit(8)
                .map(p -> viewMapper.toProductCard(p, viewer, rate)).toList());
        // Only approved real testimonials; hidden on UI when empty
        out.put("testimonials", testimonialRepository.findByApprovedTrueOrderByCreatedAtDesc());
        out.put("contentBlocks", contentBlockRepository.findAll().stream()
                .collect(LinkedHashMap::new, (m, b) -> m.put(b.getBlockKey(), Map.of("title", b.getTitle() == null ? "" : b.getTitle(), "body", b.getBody() == null ? "" : b.getBody())), Map::putAll));
        out.put("storeInfo", Map.of(
                "name", setting("store.name", "PUNNYAI JEWELERS"),
                "tagline", setting("store.tagline", "Crafted in Silver. Made for Generations."),
                "address", setting("store.address", ""),
                "phone", setting("store.phone", ""),
                "email", setting("store.email", ""),
                "gstin", setting("store.gstin", ""),
                "freeShippingThreshold", setting("shipping.free_threshold", "2999.00"),
                "razorpayMode", appProperties.getRazorpay().isLiveConfigured() ? "TEST/LIVE" : "SIMULATED",
                "shiprocketMode", appProperties.getShiprocket().isLiveConfigured() ? "LIVE" : "SIMULATED"
        ));
        return out;
    }

    @GetMapping("/categories")
    public List<Category> categories() {
        return categoryRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc();
    }

    @GetMapping("/collections")
    public List<CollectionEntity> collections() {
        return collectionRepository.findByActiveTrueOrderByDisplayOrderAscNameAsc();
    }

    @GetMapping("/collections/{slug}")
    public Map<String, Object> collectionDetail(@PathVariable String slug, @AuthenticationPrincipal UserPrincipal principal) {
        CollectionEntity col = collectionRepository.findBySlug(slug)
                .orElseThrow(() -> ApiException.notFound("Collection not found."));
        User viewer = resolveUser(principal);
        SilverRate rate = pricingService.getCurrentRateOrNull();
        List<Product> products = productRepository.findAll((root, q, cb) -> cb.and(
                cb.equal(root.get("status"), Product.Status.ACTIVE),
                cb.equal(root.get("collection").get("id"), col.getId())
        ));
        return Map.of("collection", col, "products", products.stream().map(p -> viewMapper.toProductCard(p, viewer, rate)).toList());
    }

    @GetMapping("/purities")
    public List<Purity> purities() {
        return purityRepository.findByActiveTrueOrderByFinenessDesc();
    }

    @GetMapping("/rates/current")
    public Map<String, Object> currentRate() {
        SilverRate r = pricingService.getCurrentRateOrNull();
        if (r == null) return Map.of("available", false);
        return Map.of("available", true, "id", r.getId(), "ratePerGram999", r.getRatePerGram999(),
                "source", r.getSource(), "isDemo", r.getIsDemo(), "effectiveFrom", r.getEffectiveFrom(),
                "notes", r.getNotes() == null ? "" : r.getNotes());
    }

    @GetMapping("/products")
    public Map<String, Object> listProducts(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String purity,
            @RequestParam(required = false) String hallmark,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) BigDecimal minWeight,
            @RequestParam(required = false) BigDecimal maxWeight,
            @RequestParam(required = false) Boolean inStock,
            @RequestParam(required = false) Boolean isNew,
            @RequestParam(required = false) Boolean bestseller,
            @RequestParam(required = false) Boolean featured,
            @RequestParam(required = false) String sort
    ) {
        User viewer = resolveUser(principal);
        SilverRate rate = pricingService.getCurrentRateOrNull();
        Specification<Product> spec = (root, query, cb) -> {
            List<Predicate> ps = new ArrayList<>();
            ps.add(cb.equal(root.get("status"), Product.Status.ACTIVE));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase() + "%";
                ps.add(cb.or(
                        cb.like(cb.lower(root.get("name")), like),
                        cb.like(cb.lower(root.get("sku")), like),
                        cb.like(cb.lower(root.get("category").get("name")), like)
                ));
            }
            if (category != null && !category.isBlank()) ps.add(cb.equal(root.get("category").get("slug"), category));
            if (purity != null && !purity.isBlank()) ps.add(cb.equal(root.get("purity").get("code"), purity));
            if (hallmark != null && !hallmark.isBlank()) ps.add(cb.like(cb.lower(root.get("hallmark")), "%" + hallmark.toLowerCase() + "%"));
            if (minWeight != null) ps.add(cb.greaterThanOrEqualTo(root.get("netWeightGrams"), minWeight));
            if (maxWeight != null) ps.add(cb.lessThanOrEqualTo(root.get("netWeightGrams"), maxWeight));
            if (Boolean.TRUE.equals(isNew)) ps.add(cb.isTrue(root.get("isNewArrival")));
            if (Boolean.TRUE.equals(bestseller)) ps.add(cb.isTrue(root.get("bestseller")));
            if (Boolean.TRUE.equals(featured)) ps.add(cb.isTrue(root.get("featured")));
            return cb.and(ps.toArray(new Predicate[0]));
        };

        List<Map<String, Object>> cards = new ArrayList<>(productRepository.findAll(spec).stream()
                .map(p -> viewMapper.toProductCard(p, viewer, rate))
                .filter(m -> {
                    if (Boolean.TRUE.equals(inStock) && !Boolean.TRUE.equals(m.get("inStock"))) return false;
                    PricingService.PriceBreakdown pb = (PricingService.PriceBreakdown) m.get("price");
                    if (minPrice != null && pb.isRateAvailable() && pb.getFinalPrice().compareTo(minPrice) < 0) return false;
                    if (maxPrice != null && pb.isRateAvailable() && pb.getFinalPrice().compareTo(maxPrice) > 0) return false;
                    return true;
                }).toList());

        if ("price_asc".equals(sort)) {
            cards.sort(Comparator.comparing(m -> ((PricingService.PriceBreakdown) m.get("price")).getFinalPrice()));
        } else if ("price_desc".equals(sort)) {
            cards.sort(Comparator.comparing((Map<String, Object> m) -> ((PricingService.PriceBreakdown) m.get("price")).getFinalPrice()).reversed());
        } else if ("weight_desc".equals(sort)) {
            cards.sort(Comparator.comparing((Map<String, Object> m) -> (BigDecimal) m.get("netWeightGrams")).reversed());
        }
        return Map.of("items", cards, "total", cards.size(), "rateAvailable", rate != null,
                "currentRate999", rate == null ? null : rate.getRatePerGram999());
    }

    @GetMapping("/products/suggestions")
    public List<Map<String, Object>> suggestions(@RequestParam String q) {
        if (q == null || q.trim().length() < 2) return List.of();
        String like = "%" + q.trim().toLowerCase() + "%";
        return productRepository.findAll((root, query, cb) -> cb.and(
                cb.equal(root.get("status"), Product.Status.ACTIVE),
                cb.or(cb.like(cb.lower(root.get("name")), like), cb.like(cb.lower(root.get("sku")), like))
        )).stream().limit(6).map(p -> Map.<String, Object>of(
                "slug", p.getSlug(), "name", p.getName(), "category", p.getCategory().getName(),
                "sku", p.getSku(), "isDemo", p.getIsDemo()
        )).toList();
    }

    @GetMapping("/products/{slug}")
    public Map<String, Object> productDetail(@PathVariable String slug, @AuthenticationPrincipal UserPrincipal principal) {
        Product p = productRepository.findBySlug(slug)
                .filter(prod -> prod.getStatus() == Product.Status.ACTIVE)
                .orElseThrow(() -> ApiException.notFound("Product not found."));
        User viewer = resolveUser(principal);
        SilverRate rate = pricingService.getCurrentRateOrNull();
        Map<String, Object> detail = viewMapper.toProductDetail(p, viewer, rate);
        List<Map<String, Object>> related = productRepository.findByStatusAndCategoryIdAndIdNot(Product.Status.ACTIVE, p.getCategory().getId(), p.getId())
                .stream().limit(4).map(r -> viewMapper.toProductCard(r, viewer, rate)).toList();
        detail.put("related", related);
        return detail;
    }

    public record ReviewReq(@Min(1) @Max(5) int rating, String title, @NotBlank String comment, String authorName) {}

    @PostMapping("/products/{slug}/reviews")
    @Transactional
    public Map<String, Object> submitReview(@PathVariable String slug, @AuthenticationPrincipal UserPrincipal principal,
                                            @Valid @RequestBody ReviewReq req) {
        Product p = productRepository.findBySlug(slug).orElseThrow(() -> ApiException.notFound("Product not found."));
        User user = resolveUser(principal);
        String author = user != null ? user.getFullName() : (req.authorName() == null || req.authorName().isBlank() ? "Verified Visitor" : req.authorName());
        Review r = reviewRepository.save(Review.builder()
                .product(p).user(user).authorName(author).rating(req.rating()).title(req.title()).comment(req.comment())
                .verifiedPurchase(false).approved(false).isDemo(false).build());
        return Map.of("id", r.getId(), "message", "Thank you! Your review has been submitted for moderation.");
    }

    @GetMapping("/shipping/serviceability")
    public Map<String, Object> serviceability(@RequestParam String pincode,
                                              @RequestParam(defaultValue = "0.25") BigDecimal weightKg,
                                              @RequestParam(defaultValue = "false") boolean cod) {
        String pickup = setting("store.pickup_pincode", "400001");
        List<ShiprocketService.CourierOption> options = shiprocketService.checkServiceability(pickup, pincode, weightKg, cod);
        return Map.of("pincode", pincode, "serviceable", !options.isEmpty(), "couriers", options,
                "mode", appProperties.getShiprocket().isLiveConfigured() ? "LIVE" : "SIMULATED");
    }

    public record NewsletterReq(@NotBlank @Email String email) {}

    @PostMapping("/newsletter")
    @Transactional
    public Map<String, Object> newsletter(@Valid @RequestBody NewsletterReq req) {
        String email = req.email().trim().toLowerCase();
        newsletterRepository.findByEmailIgnoreCase(email).orElseGet(() ->
                newsletterRepository.save(NewsletterSubscriber.builder().email(email).subscribed(true).build()));
        return Map.of("message", "Thank you for subscribing to PUNNYAI JEWELERS updates.");
    }

    public record ContactReq(@NotBlank String name, @NotBlank @Email String email, String phone, String subject, @NotBlank String message) {}

    @PostMapping("/contact")
    @Transactional
    public Map<String, Object> contact(@Valid @RequestBody ContactReq req) {
        ContactEnquiry e = contactRepository.save(ContactEnquiry.builder()
                .name(req.name()).email(req.email()).phone(req.phone()).subject(req.subject()).message(req.message()).build());
        return Map.of("id", e.getId(), "message", "Your enquiry has been received. Our team will respond shortly.");
    }

    public record WholesaleEnquiryReq(@NotBlank String businessName, @NotBlank String contactName,
                                      @NotBlank @Email String email, @NotBlank String phone,
                                      String gstin, String pan, String businessAddress, String city,
                                      String state, String pincode, String estimatedMonthlyVolume, String notes) {}

    @PostMapping("/wholesale/enquiry")
    @Transactional
    public Map<String, Object> wholesaleEnquiry(@Valid @RequestBody WholesaleEnquiryReq req,
                                                @AuthenticationPrincipal UserPrincipal principal) {
        User user = resolveUser(principal);
        WholesaleProfile ws = wholesaleProfileRepository.save(WholesaleProfile.builder()
                .user(user)
                .businessName(req.businessName())
                .contactName(req.contactName())
                .email(req.email().trim().toLowerCase())
                .phone(req.phone())
                .gstin(req.gstin())
                .pan(req.pan())
                .businessAddress(req.businessAddress())
                .city(req.city())
                .state(req.state())
                .pincode(req.pincode())
                .estimatedMonthlyVolume(req.estimatedMonthlyVolume())
                .notes(req.notes())
                .status(WholesaleProfile.Status.PENDING)
                .build());
        if (user != null) {
            notificationService.notifyAllChannels("WS_ENQ:" + ws.getId(), user, "WHOLESALE_SUBMITTED",
                    "Wholesale enquiry received",
                    "Thank you for applying for a wholesale account for " + ws.getBusinessName() + ". Our team will review your documents shortly.");
        }
        return Map.of("id", ws.getId(), "status", ws.getStatus().name(),
                "message", "Wholesale enquiry submitted successfully. You may upload GST/business documents next.");
    }

    @PostMapping("/wholesale/enquiry/{id}/documents")
    @Transactional
    public Map<String, Object> uploadWholesaleDoc(@PathVariable Long id,
                                                  @RequestParam("docType") String docType,
                                                  @RequestParam("file") MultipartFile file) {
        WholesaleProfile ws = wholesaleProfileRepository.findById(id)
                .orElseThrow(() -> ApiException.notFound("Wholesale enquiry not found."));
        FileStorageService.StoredFile stored = fileStorageService.store(file, "wholesale");
        WholesaleDocument doc = wholesaleDocumentRepository.save(WholesaleDocument.builder()
                .wholesaleProfile(ws)
                .docType(docType)
                .fileName(stored.fileName())
                .fileUrl(stored.url())
                .mimeType(stored.mimeType())
                .sizeBytes(stored.sizeBytes())
                .build());
        return Map.of("id", doc.getId(), "fileName", doc.getFileName(), "url", doc.getFileUrl());
    }

    @GetMapping("/wholesale/me")
    public Map<String, Object> myWholesale(@AuthenticationPrincipal UserPrincipal principal) {
        WholesaleProfile ws = wholesaleProfileRepository.findByUserId(principal.getId()).orElse(null);
        if (ws == null) return Map.of("enrolled", false);
        return Map.of("enrolled", true, "profile", viewMapper.toWholesaleDto(ws),
                "documents", wholesaleDocumentRepository.findByWholesaleProfileId(ws.getId()).stream().map(d -> Map.of(
                        "id", d.getId(), "docType", d.getDocType(), "fileName", d.getFileName(), "fileUrl", d.getFileUrl()
                )).toList());
    }

    private String setting(String key, String fallback) {
        return storeSettingRepository.findBySettingKey(key).map(StoreSetting::getSettingValue).orElse(fallback);
    }
}
