package com.threadtrace.threadtrace.domain.entity;

import com.threadtrace.threadtrace.domain.enums.LotStatus;
import com.threadtrace.threadtrace.domain.enums.UnitType;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lots", indexes = {
        @Index(name = "idx_lot_code", columnList = "lotCode"),
        @Index(name = "idx_lot_style", columnList = "styleCode"),
        @Index(name = "idx_lot_brand", columnList = "brandCode")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Lot {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String lotCode;

    @NotBlank
    @Column(nullable = false)
    private String styleCode;

    @NotBlank
    @Column(nullable = false)
    private String brandCode;

    @NotBlank
    @Column(nullable = false)
    private String materialDescription;

    @NotNull
    @PositiveOrZero
    @Column(nullable = false)
    private Double quantity;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private UnitType unit;

    @Builder.Default
    @Column(nullable = false)
    private Double organicPercentage = 0.0;

    @Builder.Default
    @Column(nullable = false)
    private Double recycledPercentage = 0.0;

    @NotNull
    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LotStatus status = LotStatus.RECEIVED;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "current_facility_id")
    private Facility currentFacility;

    // Confidential field hidden from Public view (FR8)
    private BigDecimal unitPriceUsd;

    @Builder.Default
    @Column(nullable = false)
    private boolean orphanFlagged = false;

    @Builder.Default
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}