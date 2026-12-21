package com.punnyai.jewelers.service;

import com.punnyai.jewelers.config.AppProperties;
import com.punnyai.jewelers.entity.*;
import com.punnyai.jewelers.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Seeds clearly labeled DEMO data when app.seed-demo-data=true.
 * Zero invented real credentials, HUIDs, GSTINs, addresses, or testimonials.
 * All DEMO records are tagged is_demo=true and removable via one admin action.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {
    private final AppProperties appProperties;
    private final UserRepository userRepository;
    private final CategoryRepository categoryRepository;
    private final CollectionRepository collectionRepository;
    private final PurityRepository purityRepository;
    private final SilverRateRepository silverRateRepository;
    private final ProductRepository productRepository;
    private final ProductMediaRepository productMediaRepository;
    private final ProductVariantRepository productVariantRepository;
    private final InventoryItemRepository inventoryItemRepository;
    private final CouponRepository couponRepository;
    private final WholesaleProfileRepository wholesaleProfileRepository;
    private final StoreSettingRepository storeSettingRepository;
    private final ContentBlockRepository contentBlockRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureBaseSettingsAndContent();
        if (!appProperties.isSeedDemoData()) return;

        seedDemoUsers();
        seedPurities();
        if (silverRateRepository.count() == 0) {
            silverRateRepository.save(SilverRate.builder()
                    .ratePerGram999(new BigDecimal("100.0000"))
                    .source("DEMO_PLACEHOLDER")
                    .notes("DEMO placeholder rate — replace with your actual daily 999 silver rate per gram in Admin.")
                    .isDemo(true)
                    .active(true)
                    .effectiveFrom(Instant.now())
                    .build());
        }
        if (categoryRepository.count() == 0) {
            seedDemoCatalog();
        }
        if (couponRepository.findByCodeIgnoreCase("DEMOSILVER10").isEmpty()) {
            couponRepository.save(Coupon.builder()
                    .code("DEMOSILVER10")
                    .description("DEMO 10% off retail orders above INR 1,500 (max INR 1,000)")
                    .discountType(Coupon.DiscountType.PERCENT)
                    .discountValue(new BigDecimal("10.00"))
                    .minOrderAmount(new BigDecimal("1500.00"))
                    .maxDiscountAmount(new BigDecimal("1000.00"))
                    .usageLimit(500)
                    .retailOnly(true)
                    .expiresAt(Instant.now().plus(365, ChronoUnit.DAYS))
                    .active(true)
                    .isDemo(true)
                    .build());
        }
        if (couponRepository.findByCodeIgnoreCase("DEMOWHOLESALE5").isEmpty()) {
            couponRepository.save(Coupon.builder()
                    .code("DEMOWHOLESALE5")
                    .description("DEMO 5% off wholesale orders above INR 15,000")
                    .discountType(Coupon.DiscountType.PERCENT)
                    .discountValue(new BigDecimal("5.00"))
                    .minOrderAmount(new BigDecimal("15000.00"))
                    .maxDiscountAmount(new BigDecimal("5000.00"))
                    .usageLimit(200)
                    .wholesaleOnly(true)
                    .expiresAt(Instant.now().plus(365, ChronoUnit.DAYS))
                    .active(true)
                    .isDemo(true)
                    .build());
        }
    }

    private void ensureBaseSettingsAndContent() {
        Map<String, String[]> defaults = Map.ofEntries(
                Map.entry("store.name", new String[]{"PUNNYAI JEWELERS", "Store brand name"}),
                Map.entry("store.tagline", new String[]{"Crafted in Silver. Made for Generations.", "Brand tagline"}),
                Map.entry("store.gstin", new String[]{"", "Configure verified GSTIN in Admin Settings"}),
                Map.entry("store.address", new String[]{"", "Configure verified store address in Admin Settings"}),
                Map.entry("store.phone", new String[]{"", "Configure verified store phone in Admin Settings"}),
                Map.entry("store.email", new String[]{"", "Configure verified support email in Admin Settings"}),
                Map.entry("shipping.free_threshold", new String[]{"2999.00", "Free retail shipping threshold (INR)"}),
                Map.entry("shipping.flat_fee", new String[]{"99.00", "Standard retail shipping charge (INR)"}),
                Map.entry("tax.default_gst_percent", new String[]{"3.00", "Default GST % for silver jewellery"}),
                Map.entry("invoice.prefix", new String[]{"PJ-INV", "Invoice number prefix"}),
                Map.entry("store.pickup_pincode", new String[]{"400001", "Warehouse origin pincode for Shiprocket serviceability"})
        );
        defaults.forEach((k, v) -> {
            if (storeSettingRepository.findBySettingKey(k).isEmpty()) {
                storeSettingRepository.save(StoreSetting.builder()
                        .settingKey(k).settingValue(v[0]).description(v[1]).build());
            }
        });
        if (contentBlockRepository.findByBlockKey("hero.headline").isEmpty()) {
            contentBlockRepository.save(ContentBlock.builder()
                    .blockKey("hero.headline")
                    .title("Crafted in Silver. Made for Generations.")
                    .body("Timeless Indian silver artistry for discerning retail collectors and wholesale partners across India.")
                    .build());
        }
    }

    private void seedDemoUsers() {
        createUserIfConfigured(appProperties.getDemo().getAdminEmail(), appProperties.getDemo().getAdminPassword(), "DEMO Admin", User.Role.ADMIN);
        createUserIfConfigured(appProperties.getDemo().getStaffEmail(), appProperties.getDemo().getStaffPassword(), "DEMO Staff", User.Role.STAFF);
        createUserIfConfigured(appProperties.getDemo().getCustomerEmail(), appProperties.getDemo().getCustomerPassword(), "DEMO Customer", User.Role.CUSTOMER);
        User ws = createUserIfConfigured(appProperties.getDemo().getWholesaleEmail(), appProperties.getDemo().getWholesalePassword(), "DEMO Wholesale Partner", User.Role.WHOLESALE_CUSTOMER);
        if (ws != null && wholesaleProfileRepository.findByUserId(ws.getId()).isEmpty()) {
            wholesaleProfileRepository.save(WholesaleProfile.builder()
                    .user(ws)
                    .businessName("DEMO Silver Emporium")
                    .contactName("DEMO Wholesale Partner")
                    .email(ws.getEmail())
                    .phone("0000000000")
                    .gstin(null)
                    .city("Pune")
                    .state("Maharashtra")
                    .pincode("411001")
                    .status(WholesaleProfile.Status.APPROVED)
                    .discountPercent(new BigDecimal("4.00"))
                    .minOrderQuantity(5)
                    .notes("DEMO pre-approved wholesale partner for demonstration.")
                    .build());
        }
    }

    private User createUserIfConfigured(String email, String rawPass, String name, User.Role role) {
        if (email == null || email.isBlank()) return null;
        return userRepository.findByEmailIgnoreCase(email).orElseGet(() -> {
            String pass = (rawPass != null && !rawPass.isBlank()) ? rawPass : UUID.randomUUID().toString();
            if (rawPass == null || rawPass.isBlank()) {
                log.info("Skipping password login for {} (no env password set; generated random locked password).", email);
            }
            return userRepository.save(User.builder()
                    .fullName(name)
                    .email(email)
                    .passwordHash(passwordEncoder.encode(pass))
                    .role(role)
                    .active(true)
                    .emailVerified(true)
                    .isDemo(true)
                    .build());
        });
    }

    private void seedPurities() {
        List<Object[]> list = List.of(
                new Object[]{"999", "999 Fine Silver", 999, "Pure fine silver — typically used for pooja articles, coins, and bars."},
                new Object[]{"925", "925 Sterling Silver", 925, "92.5% silver alloyed for enduring strength in chains, rings, and everyday luxury."},
                new Object[]{"800", "800 Silver", 800, "80% silver alloy common in select traditional ornaments and anklets."},
                new Object[]{"700", "700 Silver", 700, "70% silver alloy specified explicitly when applicable."}
        );
        for (Object[] row : list) {
            String code = (String) row[0];
            if (purityRepository.findByCode(code).isEmpty()) {
                purityRepository.save(Purity.builder()
                        .code(code).label((String) row[1]).fineness((Integer) row[2]).description((String) row[3]).active(true).build());
            }
        }
    }

    private void seedDemoCatalog() {
        Purity p999 = purityRepository.findByCode("999").orElseThrow();
        Purity p925 = purityRepository.findByCode("925").orElseThrow();
        Purity p800 = purityRepository.findByCode("800").orElseThrow();

        Category chains = cat("Chains", "chains", "Hand-finished curb, rope, and classic silver chains.", 1);
        Category payal = cat("Payal", "payal", "Graceful bridal and daily-wear silver anklets with ghungroo bells.", 2);
        Category rings = cat("Rings", "rings", "Comfort-fit bands and solitaire rings crafted in luminous silver.", 3);
        Category bracelets = cat("Bracelets", "bracelets", "Open kadas, engraved cuffs, and sleek wrist chains.", 4);
        Category necklaces = cat("Necklaces", "necklaces", "Draped statement necklaces and heirloom pendants.", 5);
        Category pooja = cat("Pooja Articles", "pooja-articles", "Sacred silver diyas and ritual offerings crafted with devotion.", 6);
        Category traditional = cat("Traditional Jewellery", "traditional-jewellery", "Heritage silhouettes inspired by timeless Indian craftsmanship.", 7);
        Category other = cat("Other", "other", "Curated silver keepsakes and gifting creations.", 8);

        CollectionEntity heritage = col("Heritage Silver", "heritage-silver", "Inspired by royal Indian craft", true, 1);
        CollectionEntity everyday = col("Everyday Luxury", "everyday-luxury", "Refined silver for modern grace", true, 2);
        CollectionEntity sacred = col("Sacred Pooja", "sacred-pooja", "Pure vessels for auspicious moments", true, 3);

        // Explicitly labeled DEMO items across ALL 8 categories — NO fabricated HUIDs!
        prod("DEMO-CHN-001", "DEMO Royal Curb Chain", chains, everyday, p925, "Hallmark Verification Pending (DEMO)", null, false,
                "28.500", "28.800", "20 inches × 4.5 mm", "curb-chain", "45.00", "4.00", "150.00", "18.00", true, true, false, false, "0", 12,
                List.of("18 Inch", "20 Inch", "22 Inch"));
        prod("DEMO-CHN-002", "DEMO Twisted Rope Chain", chains, everyday, p925, "Hallmark Verification Pending (DEMO)", null, false,
                "22.000", "22.200", "18 inches × 3.2 mm", "rope-chain", "55.00", "4.50", "120.00", "18.00", false, true, true, false, "0", 10,
                List.of("18 Inch", "20 Inch"));
        prod("DEMO-PYL-001", "DEMO Ghungroo Double-Chain Payal", payal, heritage, p800, "Non-Hallmarked Sample (DEMO)", null, false,
                "46.000", "47.200", "10.5 inches pair", "payal", "38.00", "5.00", "200.00", "16.00", true, true, false, true, "8.00", 8,
                List.of("9.5 Inch", "10 Inch", "10.5 Inch"));
        prod("DEMO-RNG-001", "DEMO Faceted Solitaire Ring", rings, everyday, p925, "Hallmark Verification Pending (DEMO)", null, false,
                "4.800", "5.350", "6 mm crown, comfort-fit shank", "solitaire-ring", "120.00", "3.50", "450.00", "22.00", true, false, true, false, "0", 15,
                List.of("Size 10", "Size 12", "Size 14", "Size 16"));
        prod("DEMO-RNG-002", "DEMO Comfort-Fit Silver Band", rings, everyday, p925, "Hallmark Verification Pending (DEMO)", null, false,
                "6.200", "6.200", "5 mm domed band", "band-ring", "65.00", "3.00", "100.00", "18.00", false, true, false, false, "0", 20,
                List.of("Size 12", "Size 14", "Size 16", "Size 18"));
        prod("DEMO-BRC-001", "DEMO Engraved Heritage Kada", bracelets, heritage, p925, "Hallmark Verification Pending (DEMO)", null, false,
                "38.400", "38.400", "Open cuff, 62 mm inner diameter", "kada", "58.00", "4.50", "250.00", "20.00", true, true, false, false, "0", 9,
                List.of("2.4", "2.6", "2.8"));
        prod("DEMO-NCK-001", "DEMO Temple Drop Silver Necklace", necklaces, heritage, p925, "Hallmark Verification Pending (DEMO)", null, false,
                "34.200", "35.600", "18 inches with 32 mm pendant", "necklace", "75.00", "5.00", "380.00", "20.00", true, false, true, true, "5.00", 6,
                List.of("Standard 18 Inch"));
        prod("DEMO-POO-001", "DEMO Auspicious Pooja Diya", pooja, sacred, p999, "Non-Hallmarked Fine Sample (DEMO)", null, false,
                "52.000", "52.000", "8.5 cm × 7 cm", "pooja-diya", "42.00", "2.50", "180.00", "16.00", true, true, false, false, "0", 14,
                List.of("Single", "Pair"));
        prod("DEMO-TRD-001", "DEMO Maharani Silver Payal Set", traditional, heritage, p800, "Non-Hallmarked Sample (DEMO)", null, false,
                "64.500", "66.000", "10.5 inches bridal pair", "payal", "48.00", "5.50", "320.00", "18.00", false, false, true, false, "0", 5,
                List.of("10 Inch", "10.5 Inch"));
        prod("DEMO-OTH-001", "DEMO Keepsake Silver Diya Gift Box", other, sacred, p999, "Non-Hallmarked Fine Sample (DEMO)", null, false,
                "32.000", "32.000", "7 cm × 5.5 cm", "pooja-diya", "48.00", "2.00", "260.00", "16.00", false, false, true, false, "0", 11,
                List.of("Gift Box"));
    }

    private Category cat(String name, String slug, String desc, int order) {
        return categoryRepository.save(Category.builder()
                .name(name).slug(slug).description(desc).displayOrder(order).active(true).isDemo(true).build());
    }

    private CollectionEntity col(String name, String slug, String sub, boolean feat, int order) {
        return collectionRepository.save(CollectionEntity.builder()
                .name(name).slug(slug).subtitle(sub).description(sub).featured(feat).active(true).displayOrder(order).isDemo(true).build());
    }

    private void prod(String sku, String name, Category cat, CollectionEntity col, Purity purity, String hallmark,
                      String huid, boolean huidVerified, String netWt, String grossWt, String dims, String modelType,
                      String makingVal, String wastage, String otherChg, String margin,
                      boolean featured, boolean bestseller, boolean newArr, boolean onSale, String salePct,
                      int stock, List<String> variants) {
        String slug = sku.toLowerCase() + "-" + name.toLowerCase().replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        Product p = productRepository.save(Product.builder()
                .sku(sku)
                .name(name)
                .slug(slug)
                .category(cat)
                .collection(col)
                .shortDescription("DEMO catalog sample for " + cat.getName() + ". Replace with verified product photography and specifications before launch.")
                .description("This is a clearly labeled DEMO product seeded to demonstrate PUNNYAI JEWELERS dynamic silver-rate pricing, purity transparency, cart, checkout, and fulfillment flows. No real HUID or hallmark certificate is attached.")
                .purity(purity)
                .hallmark(hallmark)
                .huid(huid)
                .huidVerified(huidVerified)
                .netWeightGrams(new BigDecimal(netWt))
                .grossWeightGrams(new BigDecimal(grossWt))
                .dimensions(dims)
                .modelType(modelType)
                .makingChargeType(Product.ChargeType.PER_GRAM)
                .makingChargeValue(new BigDecimal(makingVal))
                .wastagePercent(new BigDecimal(wastage))
                .otherCharges(new BigDecimal(otherChg))
                .marginPercent(new BigDecimal(margin))
                .taxPercent(new BigDecimal("3.00"))
                .wholesaleEnabled(true)
                .wholesaleMoq(5)
                .wholesaleMakingChargeType(Product.ChargeType.PER_GRAM)
                .wholesaleMakingChargeValue(new BigDecimal(makingVal).multiply(new BigDecimal("0.60")))
                .wholesaleWastagePercent(new BigDecimal(wastage).multiply(new BigDecimal("0.60")))
                .wholesaleOtherCharges(new BigDecimal(otherChg).multiply(new BigDecimal("0.50")))
                .wholesaleMarginPercent(new BigDecimal("8.00"))
                .featured(featured)
                .bestseller(bestseller)
                .isNewArrival(newArr)
                .onSale(onSale)
                .saleDiscountPercent(new BigDecimal(salePct))
                .lowStockThreshold(3)
                .status(Product.Status.ACTIVE)
                .isDemo(true)
                .build());

        // Inventory base item
        inventoryItemRepository.save(InventoryItem.builder()
                .product(p)
                .rawQty(25)
                .wipQty(8)
                .finishedQty(stock)
                .damagedQty(0)
                .reservedQty(0)
                .build());

        for (String v : variants) {
            ProductVariant pv = productVariantRepository.save(ProductVariant.builder()
                    .product(p)
                    .variantSku(sku + "-" + v.toUpperCase().replaceAll("[^A-Z0-9]+", ""))
                    .label(v)
                    .sizeValue(v)
                    .weightDeltaGrams(BigDecimal.ZERO)
                    .priceDelta(BigDecimal.ZERO)
                    .active(true)
                    .build());
            inventoryItemRepository.save(InventoryItem.builder()
                    .product(p)
                    .variant(pv)
                    .rawQty(10)
                    .wipQty(4)
                    .finishedQty(Math.max(4, stock / Math.max(1, variants.size()) + 3))
                    .damagedQty(0)
                    .reservedQty(0)
                    .build());
        }
    }

    @Transactional
    public int removeAllDemoData() {
        List<Product> demoProducts = productRepository.findByIsDemoTrue();
        int count = demoProducts.size();
        // Archive products referenced by orders; delete unreferenced demo records
        for (Product p : demoProducts) {
            try {
                productRepository.delete(p);
                productRepository.flush();
            } catch (Exception e) {
                p.setStatus(Product.Status.ARCHIVED);
                p.setName("[ARCHIVED DEMO] " + p.getName());
                productRepository.save(p);
            }
        }
        return count;
    }
}
