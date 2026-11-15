package com.threadtrace.threadtrace.domain.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "lot_lineage", indexes = {
        @Index(name = "idx_lineage_parent", columnList = "parent_lot_id"),
        @Index(name = "idx_lineage_child", columnList = "child_lot_id")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LotLineage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parent_lot_id", nullable = false)
    private Lot parentLot;

    @NotNull
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "child_lot_id", nullable = false)
    private Lot childLot;

    @NotBlank
    @Column(nullable = false)
    private String processStep;

    @NotNull
    @Positive
    @Column(nullable = false)
    private Double allocatedQuantity;

    @Builder.Default
    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}