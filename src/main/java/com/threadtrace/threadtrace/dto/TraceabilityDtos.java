package com.threadtrace.threadtrace.dto;

import com.threadtrace.threadtrace.pattern.strategy.EnvironmentalImpactStrategy.StepImpact;

import java.io.Serializable;
import java.util.List;
import java.util.Set;

public final class TraceabilityDtos {

    private TraceabilityDtos() {}

    public record ProcessStepDto(
            String processStep,
            String facilityName,
            String partyName,
            double allocatedQuantity,
            StepImpact environmentalImpact
    ) implements Serializable {}

    public record TraceTreeNodeDto(
            String lotCode,
            String materialDescription,
            String brandCode,
            double organicPercentage,
            double recycledPercentage,
            boolean orphanFlagged,
            int depth,
            List<ProcessStepDto> processes,
            List<TraceTreeNodeDto> linkedLots
    ) implements Serializable {}

    public record TraceAuditSummaryDto(
            int totalLotsVisited,
            int totalProcessStepsVisited,
            List<String> orphanLots,
            List<String> unverifiedFacilityAlerts,
            Set<String> involvedParties
    ) implements Serializable {}

    public record EnvironmentalSummaryDto(
            String strategyUsed,
            double totalWaterLiters,
            double totalEnergyKwh,
            double totalCo2eKg
    ) implements Serializable {}

    public record TraceReportResponse(
            String direction,
            String rootLotCode,
            long queryExecutionMs,
            TraceTreeNodeDto traceTree,
            TraceAuditSummaryDto auditSummary,
            EnvironmentalSummaryDto environmentalFootprint
    ) implements Serializable {}
}