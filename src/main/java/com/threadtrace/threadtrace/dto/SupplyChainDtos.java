package com.threadtrace.threadtrace.dto;

import com.threadtrace.threadtrace.domain.enums.LotStatus;
import com.threadtrace.threadtrace.domain.enums.PartyType;
import com.threadtrace.threadtrace.domain.enums.UnitType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class SupplyChainDtos {

    private SupplyChainDtos() {}

    public record CreatePartyRequest(
            @NotBlank String code,
            @NotBlank String name,
            @NotNull PartyType type,
            @NotBlank String country,
            String exactAddress,
            @PositiveOrZero Integer workerCount
    ) {}

    public record PartyResponse(
            UUID id,
            String code,
            String name,
            PartyType type,
            String country,
            String exactAddress,
            Integer workerCount
    ) {}

    public record CreateFacilityRequest(
            @NotBlank String facilityCode,
            @NotBlank String name,
            @NotBlank String location,
            String productionLine,
            @NotBlank String partyCode
    ) {}

    public record FacilityResponse(
            UUID id,
            String facilityCode,
            String name,
            String location,
            String productionLine,
            String partyCode,
            String partyName
    ) {}

    public record CreateLotRequest(
            @NotBlank String lotCode,
            @NotBlank String styleCode,
            @NotBlank String brandCode,
            @NotBlank String materialDescription,
            @NotNull @Positive Double quantity,
            @NotNull UnitType unit,
            @Min(0) @Max(100) Double organicPercentage,
            @Min(0) @Max(100) Double recycledPercentage,
            String facilityCode,
            @PositiveOrZero BigDecimal unitPriceUsd
    ) {}

    public record RecordEventRequest(
            @NotBlank String eventType,
            @NotNull @Positive Double inputQuantity,
            @NotNull @PositiveOrZero Double outputQuantity,
            @NotNull UnitType unit,
            String facilityCode,
            String notes,
            Boolean strictBlock
    ) {}

    public record ParentInput(@NotBlank String parentLotCode, @NotNull @Positive Double allocatedQuantity) {}

    public record ChildOutput(
            @NotBlank String childLotCode,
            @NotBlank String styleCode,
            @NotBlank String materialDescription,
            @NotNull @Positive Double quantity,
            @NotNull UnitType unit,
            @Min(0) @Max(100) Double organicPercentage,
            @Min(0) @Max(100) Double recycledPercentage,
            BigDecimal unitPriceUsd
    ) {}

    public record TransformLotRequest(
            @NotBlank String processStep,
            String facilityCode,
            @NotEmpty @Valid List<ParentInput> parents,
            @NotEmpty @Valid List<ChildOutput> children
    ) {}

    public record LotResponse(
            UUID id,
            String lotCode,
            String styleCode,
            String brandCode,
            String materialDescription,
            Double quantity,
            UnitType unit,
            Double organicPercentage,
            Double recycledPercentage,
            LotStatus status,
            String facilityCode,
            boolean orphanFlagged
    ) {}

    public record LotEventResponse(
            UUID id,
            Long sequenceNumber,
            String eventType,
            Double inputQuantity,
            Double outputQuantity,
            UnitType unit,
            String notes,
            Instant occurredAt,
            String previousHash,
            String eventHash
    ) {}
}