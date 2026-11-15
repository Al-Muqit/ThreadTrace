package com.threadtrace.threadtrace.domain.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "passport_versions", indexes = {
        @Index(name = "idx_passport_ver_unique", columnList = "passport_id, versionNumber", unique = true)
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PassportVersion {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "passport_id", nullable = false)
    private ProductPassport passport;

    @NotNull
    @Column(nullable = false)
    private Integer versionNumber;

    @NotBlank
    @Column(nullable = false)
    private String fibreComposition;

    @NotBlank
    @Column(nullable = false, columnDefinition = "TEXT")
    private String originStepsJson;

    @NotBlank
    @Column(nullable = false, columnDefinition = "TEXT")
    private String validCertificationsJson;

    @NotBlank
    @Column(nullable = false, columnDefinition = "TEXT")
    private String careAndRepairGuidance;

    @NotBlank
    @Column(nullable = false, columnDefinition = "TEXT")
    private String endOfLifeGuidance;

    @NotNull
    @Column(nullable = false)
    private Double totalWaterLiters;

    @NotNull
    @Column(nullable = false)
    private Double totalEnergyKwh;

    @NotNull
    @Column(nullable = false)
    private Double totalCo2eKg;

    // Extensible custom fields added via config without changing lineage code (QA5)
    @Column(columnDefinition = "TEXT")
    private String customFieldsJson;

    // Root hash of the underlying lot event chain for verification (FR10)
    @NotBlank
    @Column(nullable = false, length = 64)
    private String integrityProofHash;

    @Builder.Default
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}