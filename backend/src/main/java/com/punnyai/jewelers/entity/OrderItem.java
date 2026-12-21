package com.punnyai.jewelers.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity
@Table(name = "order_items")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class OrderItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "variant_id")
    private ProductVariant variant;

    @Column(name = "sku_snapshot", nullable = false, length = 100)
    private String skuSnapshot;

    @Column(name = "product_name_snapshot", nullable = false, length = 200)
    private String productNameSnapshot;

    @Column(name = "variant_label_snapshot", length = 120)
    private String variantLabelSnapshot;

    @Column(name = "purity_label_snapshot", nullable = false, length = 100)
    private String purityLabelSnapshot;

    @Column(name = "fineness_snapshot", nullable = false)
    private Integer finenessSnapshot;

    @Column(name = "hallmark_snapshot", nullable = false, length = 120)
    private String hallmarkSnapshot;

    @Column(name = "huid_snapshot", length = 60)
    private String huidSnapshot;

    @Column(name = "net_weight_grams_snapshot", nullable = false, precision = 10, scale = 3)
    private BigDecimal netWeightGramsSnapshot;

    @Column(name = "rate_999_snapshot", nullable = false, precision = 12, scale = 4)
    private BigDecimal rate999Snapshot;

    @Column(name = "metal_cost_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal metalCostSnapshot;

    @Column(name = "making_charge_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal makingChargeSnapshot;

    @Column(name = "wastage_charge_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal wastageChargeSnapshot;

    @Column(name = "other_charge_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal otherChargeSnapshot;

    @Column(name = "margin_amount_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal marginAmountSnapshot;

    @Column(name = "tax_percent_snapshot", nullable = false, precision = 6, scale = 2)
    private BigDecimal taxPercentSnapshot;

    @Column(name = "unit_taxable_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitTaxableSnapshot;

    @Column(name = "unit_tax_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitTaxSnapshot;

    @Column(name = "unit_final_price_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal unitFinalPriceSnapshot;

    @Column(nullable = false)
    private Integer quantity;

    @Column(name = "line_total_snapshot", nullable = false, precision = 14, scale = 2)
    private BigDecimal lineTotalSnapshot;
}
