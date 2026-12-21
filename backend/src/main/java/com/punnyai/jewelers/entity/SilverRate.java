package com.punnyai.jewelers.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "silver_rates")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class SilverRate {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rate_per_gram_999", nullable = false, precision = 12, scale = 4)
    private BigDecimal ratePerGram999;

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String source = "MANUAL";

    private String notes;

    @Column(name = "is_demo", nullable = false)
    @Builder.Default
    private Boolean isDemo = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "effective_from", nullable = false)
    private Instant effectiveFrom;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @PrePersist
    void prePersist() { if (effectiveFrom == null) effectiveFrom = Instant.now(); }
}
