package com.threadtrace.threadtrace.domain.entity;

import com.threadtrace.threadtrace.domain.enums.UnitType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lot_events", indexes = {
        @Index(name = "idx_event_lot_seq", columnList = "lot_id, sequenceNumber", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LotEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lot_id", nullable = false, updatable = false)
    private Lot lot;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "facility_id", updatable = false)
    private Facility facility;

    @NotNull
    @Column(nullable = false, updatable = false)
    private Long sequenceNumber;

    @NotBlank
    @Column(nullable = false, updatable = false)
    private String eventType; // RECEIVE, CUT, SEW, WASH, DYE, FINISH, PACK, SHIP, CORRECTION

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, updatable = false)
    private Double inputQuantity;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false, updatable = false)
    private Double outputQuantity;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    private UnitType unit;

    @Column(updatable = false)
    private String notes;

    @NotNull
    @Column(nullable = false, updatable = false)
    private Instant occurredAt;

    // Tamper-evident hash chain fields (FR10)
    @NotBlank
    @Column(nullable = false, updatable = false, length = 64)
    private String previousHash;

    @NotBlank
    @Column(nullable = false, updatable = false, length = 64)
    private String eventHash;

    @PreUpdate
    @PreRemove
    private void preventModification() {
        throw new UnsupportedOperationException("LotEvent records are immutable and cannot be updated or deleted.");
    }
}