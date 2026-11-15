package com.threadtrace.threadtrace.domain.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "product_passports", indexes = {
        @Index(name = "idx_passport_code", columnList = "passportCode", unique = true),
        @Index(name = "idx_passport_brand", columnList = "brandCode")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProductPassport {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotBlank
    @Column(nullable = false, unique = true)
    private String passportCode;

    @NotBlank
    @Column(nullable = false)
    private String styleCode;

    @NotBlank
    @Column(nullable = false)
    private String shipmentCode;

    @NotBlank
    @Column(nullable = false)
    private String brandCode;

    @NotNull
    @Builder.Default
    @Column(nullable = false)
    private Integer currentVersion = 1;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "final_lot_id", nullable = false)
    private Lot finalLot;

    @Builder.Default
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Builder.Default
    @Column(nullable = false)
    private Instant updatedAt = Instant.now();
}