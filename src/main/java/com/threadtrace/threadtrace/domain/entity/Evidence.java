package com.threadtrace.threadtrace.domain.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "evidences", indexes = {
        @Index(name = "idx_evidence_valid_until", columnList = "validUntil"),
        @Index(name = "idx_evidence_cert_num", columnList = "certificateNumber")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Evidence {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String certificateNumber;

    @NotBlank
    @Column(nullable = false)
    private String certificateType; // GOTS, GRS, OCS, OEKO_TEX_100, LAB_TEST_REPORT

    @NotBlank
    @Column(nullable = false)
    private String issuer;

    @NotBlank
    @Column(nullable = false)
    private String scope;

    @NotNull
    @Column(nullable = false)
    private LocalDate validFrom;

    @NotNull
    @Column(nullable = false)
    private LocalDate validUntil;

    @NotBlank
    @Column(nullable = false)
    private String fileStoragePath;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "party_id")
    private Party party;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lot_id")
    private Lot lot;

    @Builder.Default
    @Column(nullable = false)
    private boolean expiryAlertSent = false;

    @Builder.Default
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public boolean isValidOn(LocalDate date) {
        return !date.isBefore(validFrom) && !date.isAfter(validUntil);
    }
}