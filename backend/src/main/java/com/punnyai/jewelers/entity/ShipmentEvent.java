package com.punnyai.jewelers.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.Instant;

@Entity
@Table(name = "shipment_events")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ShipmentEvent {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipment_id")
    private Shipment shipment;

    @Column(nullable = false, length = 100)
    private String status;

    @Column(length = 150)
    private String location;

    private String activity;

    @Column(name = "event_time", nullable = false)
    private Instant eventTime;

    @PrePersist
    void prePersist() { if (eventTime == null) eventTime = Instant.now(); }
}
