package com.threadtrace.threadtrace.service;

import com.threadtrace.threadtrace.domain.entity.Lot;
import com.threadtrace.threadtrace.domain.repository.LotLineageRepository;
import com.threadtrace.threadtrace.domain.repository.LotRepository;
import com.threadtrace.threadtrace.domain.repository.TraceNodeProjection;
import com.threadtrace.threadtrace.dto.TraceabilityDtos.*;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import com.threadtrace.threadtrace.exception.ResourceNotFoundException;
import com.threadtrace.threadtrace.pattern.composite.LotCompositeNode;
import com.threadtrace.threadtrace.pattern.composite.ProcessLeafNode;
import com.threadtrace.threadtrace.pattern.composite.TraceComponent;
import com.threadtrace.threadtrace.pattern.strategy.EnvironmentalImpactStrategy;
import com.threadtrace.threadtrace.pattern.strategy.EnvironmentalImpactStrategy.StepImpact;
import com.threadtrace.threadtrace.pattern.visitor.OrphanAndRiskAuditVisitor;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class TraceabilityService {

    private final LotRepository lotRepository;
    private final LotLineageRepository lotLineageRepository;
    private final Map<String, EnvironmentalImpactStrategy> strategies;

    @Cacheable(value = "traceGraph", key = "'BACKWARD:' + #lotCode + ':' + #strategyKey.toUpperCase()")
    @Transactional(readOnly = true)
    public TraceReportResponse traceBackward(String lotCode, String strategyKey) {
        long startTime = System.currentTimeMillis();
        Lot rootLot = lotRepository.findByLotCode(lotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotCode));

        EnvironmentalImpactStrategy strategy = resolveStrategy(strategyKey);
        List<TraceNodeProjection> rows = lotLineageRepository.findBackwardTrace(rootLot.getId());

        LotCompositeNode rootComposite = buildCompositeTree(rootLot, rows, true);

        // Run Visitor Pattern to detect orphan lots & missing supplier links (FR3)
        OrphanAndRiskAuditVisitor auditVisitor = new OrphanAndRiskAuditVisitor();
        rootComposite.accept(auditVisitor);

        // Convert Composite tree to Serializable DTO and roll up Strategy environmental impact (FR6)
        ImpactAccumulator accumulator = new ImpactAccumulator();
        TraceTreeNodeDto treeDto = toTreeDto(rootComposite, strategy, accumulator);

        long elapsedMs = System.currentTimeMillis() - startTime;
        return new TraceReportResponse(
                "BACKWARD",
                rootLot.getLotCode(),
                elapsedMs,
                treeDto,
                new TraceAuditSummaryDto(
                        auditVisitor.getTotalLotsVisited(),
                        auditVisitor.getTotalProcessStepsVisited(),
                        auditVisitor.getOrphanLots(),
                        auditVisitor.getUnverifiedFacilityAlerts(),
                        auditVisitor.getInvolvedParties()
                ),
                new EnvironmentalSummaryDto(
                        strategy.strategyName(),
                        round(accumulator.water),
                        round(accumulator.energy),
                        round(accumulator.co2e)
                )
        );
    }

    @Cacheable(value = "traceGraph", key = "'FORWARD:' + #lotCode + ':' + #strategyKey.toUpperCase()")
    @Transactional(readOnly = true)
    public TraceReportResponse traceForward(String lotCode, String strategyKey) {
        long startTime = System.currentTimeMillis();
        Lot rootLot = lotRepository.findByLotCode(lotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotCode));

        EnvironmentalImpactStrategy strategy = resolveStrategy(strategyKey);
        List<TraceNodeProjection> rows = lotLineageRepository.findForwardTrace(rootLot.getId());

        LotCompositeNode rootComposite = buildCompositeTree(rootLot, rows, false);

        OrphanAndRiskAuditVisitor auditVisitor = new OrphanAndRiskAuditVisitor();
        rootComposite.accept(auditVisitor);

        ImpactAccumulator accumulator = new ImpactAccumulator();
        TraceTreeNodeDto treeDto = toTreeDto(rootComposite, strategy, accumulator);

        long elapsedMs = System.currentTimeMillis() - startTime;
        return new TraceReportResponse(
                "FORWARD",
                rootLot.getLotCode(),
                elapsedMs,
                treeDto,
                new TraceAuditSummaryDto(
                        auditVisitor.getTotalLotsVisited(),
                        auditVisitor.getTotalProcessStepsVisited(),
                        auditVisitor.getOrphanLots(),
                        auditVisitor.getUnverifiedFacilityAlerts(),
                        auditVisitor.getInvolvedParties()
                ),
                new EnvironmentalSummaryDto(
                        strategy.strategyName(),
                        round(accumulator.water),
                        round(accumulator.energy),
                        round(accumulator.co2e)
                )
        );
    }

    private LotCompositeNode buildCompositeTree(Lot rootLot,
                                                List<TraceNodeProjection> rows,
                                                boolean backward) {
        Map<String, LotCompositeNode> nodeMap = new LinkedHashMap<>();

        LotCompositeNode rootNode = LotCompositeNode.builder()
                .lotCode(rootLot.getLotCode())
                .materialDescription(rootLot.getMaterialDescription())
                .brandCode(rootLot.getBrandCode())
                .organicPercentage(rootLot.getOrganicPercentage())
                .recycledPercentage(rootLot.getRecycledPercentage())
                .orphanFlagged(rootLot.isOrphanFlagged())
                .depth(0)
                .build();
        nodeMap.put(rootLot.getLotCode(), rootNode);

        for (TraceNodeProjection row : rows) {
            String anchorCode = backward ? row.getChildLotCode() : row.getParentLotCode();
            String targetCode = backward ? row.getParentLotCode() : row.getChildLotCode();

            LotCompositeNode targetNode = nodeMap.computeIfAbsent(targetCode, code ->
                    LotCompositeNode.builder()
                            .lotCode(code)
                            .materialDescription(row.getMaterialDescription())
                            .brandCode(row.getBrandCode())
                            .organicPercentage(row.getOrganicPercentage() != null ? row.getOrganicPercentage() : 0.0)
                            .recycledPercentage(row.getRecycledPercentage() != null ? row.getRecycledPercentage() : 0.0)
                            .orphanFlagged(false)
                            .depth(row.getDepth())
                            .build()
            );

            ProcessLeafNode leaf = ProcessLeafNode.builder()
                    .processStep(row.getProcessStep())
                    .facilityName(row.getFacilityName())
                    .partyName(row.getPartyName())
                    .allocatedQuantity(row.getAllocatedQuantity() != null ? row.getAllocatedQuantity() : 0.0)
                    .build();
            targetNode.addComponent(leaf);

            LotCompositeNode anchorNode = nodeMap.getOrDefault(anchorCode, rootNode);
            boolean alreadyLinked = anchorNode.getChildren().stream()
                    .anyMatch(c -> c instanceof LotCompositeNode l && l.getLotCode().equals(targetCode));
            if (!alreadyLinked && !anchorNode.getLotCode().equals(targetCode)) {
                anchorNode.addComponent(targetNode);
            }
        }
        return rootNode;
    }

    private TraceTreeNodeDto toTreeDto(LotCompositeNode node,
                                       EnvironmentalImpactStrategy strategy,
                                       ImpactAccumulator acc) {
        List<ProcessStepDto> processes = new ArrayList<>();
        List<TraceTreeNodeDto> subLots = new ArrayList<>();

        for (TraceComponent child : node.getChildren()) {
            if (child instanceof ProcessLeafNode leaf) {
                StepImpact impact = strategy.calculateStepImpact(
                        leaf.getProcessStep(),
                        leaf.getAllocatedQuantity(),
                        node.getOrganicPercentage(),
                        node.getRecycledPercentage()
                );
                acc.water += impact.waterLiters();
                acc.energy += impact.energyKwh();
                acc.co2e += impact.co2eKg();

                processes.add(new ProcessStepDto(
                        leaf.getProcessStep(),
                        leaf.getFacilityName(),
                        leaf.getPartyName(),
                        leaf.getAllocatedQuantity(),
                        impact
                ));
            } else if (child instanceof LotCompositeNode subNode) {
                subLots.add(toTreeDto(subNode, strategy, acc));
            }
        }

        return new TraceTreeNodeDto(
                node.getLotCode(),
                node.getMaterialDescription(),
                node.getBrandCode(),
                node.getOrganicPercentage(),
                node.getRecycledPercentage(),
                node.isOrphanFlagged(),
                node.getDepth(),
                processes,
                subLots
        );
    }

    private EnvironmentalImpactStrategy resolveStrategy(String strategyKey) {
        String key = (strategyKey == null || strategyKey.isBlank()) ? "STANDARD" : strategyKey.toUpperCase();
        EnvironmentalImpactStrategy strategy = strategies.get(key);
        if (strategy == null) {
            throw new DomainValidationException(
                    "Unsupported environmental impact strategy: " + key + ". Available: " + strategies.keySet());
        }
        return strategy;
    }

    private double round(double val) {
        return Math.round(val * 100.0) / 100.0;
    }

    private static class ImpactAccumulator {
        double water = 0.0;
        double energy = 0.0;
        double co2e = 0.0;
    }
}