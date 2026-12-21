package com.punnyai.jewelers.entity;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "shipments")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class Shipment {
    public enum Mode { LIVE, SIMULATED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Column(nullable = false, length = 40)
    @Builder.Default
    private String provider = "SHIPROCKET";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private Mode mode = Mode.SIMULATED;

    @Column(name = "shiprocket_order_id", length = 120)
    private String shiprocketOrderId;

    @Column(name = "shiprocket_shipment_id", length = 120)
    private String shiprocketShipmentId;

    @Column(name = "awb_code", length = 120)
    private String awbCode;

    @Column(name = "courier_id", length = 80)
    private String courierId;

    @Column(name = "courier_name", length = 150)
    private String courierName;

    @Column(name = "shipping_rate", precision = 12, scale = 2)
    private BigDecimal shippingRate;

    @Column(name = "label_url", length = 500)
    private String labelUrl;

    @Column(name = "manifest_url", length = 500)
    private String manifestUrl;

    @Column(name = "pickup_scheduled_at")
    private Instant pickupScheduledAt;

    @Column(name = "pickup_token", length = 120)
    private String pickupToken;

    @Column(nullable = false, length = 80)
    @Builder.Default
    private String status = "CREATED";

    @Column(name = "tracking_url", length = 500)
    private String trackingUrl;

    @Column(name = "weight_kg", nullable = false, precision = 8, scale = 3)
    @Builder.Default
    private BigDecimal weightKg = new BigDecimal("0.250");

    @Column(name = "is_rto", nullable = false)
    @Builder.Default
    private Boolean isRto = false;

    @OneToMany(mappedBy = "shipment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @OrderBy("eventTime DESC")
    @Builder.Default
    private List<ShipmentEvent> events = new ArrayList<>();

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
