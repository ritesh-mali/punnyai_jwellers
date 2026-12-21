package com.punnyai.jewelers.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "products")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Product {
    public enum ChargeType { PER_GRAM, FLAT, PERCENT }
    public enum Status { ACTIVE, DRAFT, ARCHIVED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String sku;

    @Column(nullable = false, length = 200)
    private String name;

    @Column(nullable = false, unique = true, length = 220)
    private String slug;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "collection_id")
    private CollectionEntity collection;

    @Column(name = "short_description", length = 400)
    private String shortDescription;

    @Column(columnDefinition = "TEXT")
    private String description;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "purity_id")
    private Purity purity;

    @Column(nullable = false, length = 120)
    private String hallmark;

    @Column(length = 60)
    private String huid;

    @Column(name = "huid_verified", nullable = false)
    @Builder.Default
    private Boolean huidVerified = false;

    @Column(name = "net_weight_grams", nullable = false, precision = 10, scale = 3)
    private BigDecimal netWeightGrams;

    @Column(name = "gross_weight_grams", precision = 10, scale = 3)
    private BigDecimal grossWeightGrams;

    @Column(length = 160)
    private String dimensions;

    @Column(name = "model_type", length = 60)
    private String modelType;

    @Column(name = "glb_url", length = 500)
    private String glbUrl;

    @Column(name = "video_url", length = 500)
    private String videoUrl;

    @Enumerated(EnumType.STRING)
    @Column(name = "making_charge_type", nullable = false, length = 20)
    @Builder.Default
    private ChargeType makingChargeType = ChargeType.PER_GRAM;

    @Column(name = "making_charge_value", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal makingChargeValue = BigDecimal.ZERO;

    @Column(name = "wastage_percent", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal wastagePercent = BigDecimal.ZERO;

    @Column(name = "other_charges", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal otherCharges = BigDecimal.ZERO;

    @Column(name = "margin_percent", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal marginPercent = BigDecimal.ZERO;

    @Column(name = "tax_percent", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal taxPercent = new BigDecimal("3.00");

    @Column(name = "wholesale_enabled", nullable = false)
    @Builder.Default
    private Boolean wholesaleEnabled = true;

    @Column(name = "wholesale_moq", nullable = false)
    @Builder.Default
    private Integer wholesaleMoq = 5;

    @Enumerated(EnumType.STRING)
    @Column(name = "wholesale_making_charge_type", nullable = false, length = 20)
    @Builder.Default
    private ChargeType wholesaleMakingChargeType = ChargeType.PER_GRAM;

    @Column(name = "wholesale_making_charge_value", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal wholesaleMakingChargeValue = BigDecimal.ZERO;

    @Column(name = "wholesale_wastage_percent", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal wholesaleWastagePercent = BigDecimal.ZERO;

    @Column(name = "wholesale_other_charges", nullable = false, precision = 12, scale = 2)
    @Builder.Default
    private BigDecimal wholesaleOtherCharges = BigDecimal.ZERO;

    @Column(name = "wholesale_margin_percent", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal wholesaleMarginPercent = BigDecimal.ZERO;

    @Column(nullable = false)
    @Builder.Default
    private Boolean featured = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean bestseller = false;

    @Column(name = "is_new_arrival", nullable = false)
    @Builder.Default
    private Boolean isNewArrival = false;

    @Column(name = "on_sale", nullable = false)
    @Builder.Default
    private Boolean onSale = false;

    @Column(name = "sale_discount_percent", nullable = false, precision = 6, scale = 2)
    @Builder.Default
    private BigDecimal saleDiscountPercent = BigDecimal.ZERO;

    @Column(name = "low_stock_threshold", nullable = false)
    @Builder.Default
    private Integer lowStockThreshold = 3;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Status status = Status.ACTIVE;

    @Column(name = "is_demo", nullable = false)
    @Builder.Default
    private Boolean isDemo = false;

    @Column(name = "seo_title", length = 200)
    private String seoTitle;

    @Column(name = "seo_description", length = 320)
    private String seoDescription;

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("displayOrder ASC, id ASC")
    @Builder.Default
    private List<ProductMedia> media = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ProductVariant> variants = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void preUpdate() { updatedAt = Instant.now(); }
}
