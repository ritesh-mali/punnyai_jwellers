package com.punnyai.jewelers.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "inventory_items", uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "variant_id"}))
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class InventoryItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "variant_id")
    private ProductVariant variant;

    @Column(name = "raw_qty", nullable = false)
    @Builder.Default
    private Integer rawQty = 0;

    @Column(name = "wip_qty", nullable = false)
    @Builder.Default
    private Integer wipQty = 0;

    @Column(name = "finished_qty", nullable = false)
    @Builder.Default
    private Integer finishedQty = 0;

    @Column(name = "damaged_qty", nullable = false)
    @Builder.Default
    private Integer damagedQty = 0;

    @Column(name = "reserved_qty", nullable = false)
    @Builder.Default
    private Integer reservedQty = 0;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public int getAvailableQty() {
        return Math.max(0, (finishedQty == null ? 0 : finishedQty) - (reservedQty == null ? 0 : reservedQty));
    }

    @PrePersist
    @PreUpdate
    void touch() { updatedAt = Instant.now(); }
}
