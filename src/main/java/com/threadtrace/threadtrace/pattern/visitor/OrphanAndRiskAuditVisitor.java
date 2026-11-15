package com.threadtrace.threadtrace.pattern.visitor;

import com.threadtrace.threadtrace.pattern.composite.LotCompositeNode;
import com.threadtrace.threadtrace.pattern.composite.ProcessLeafNode;
import lombok.Getter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Getter
public class OrphanAndRiskAuditVisitor implements TraceVisitor {

    private int totalLotsVisited = 0;
    private int totalProcessStepsVisited = 0;
    private final List<String> orphanLots = new ArrayList<>();
    private final List<String> unverifiedFacilityAlerts = new ArrayList<>();
    private final Set<String> involvedParties = new LinkedHashSet<>();

    @Override
    public void visit(LotCompositeNode lotNode) {
        totalLotsVisited++;
        if (lotNode.isOrphanFlagged()) {
            orphanLots.add(lotNode.getLotCode());
        }
    }

    @Override
    public void visit(ProcessLeafNode processNode) {
        totalProcessStepsVisited++;
        if (processNode.getPartyName() != null && !processNode.getPartyName().isBlank()) {
            involvedParties.add(processNode.getPartyName());
        } else {
            unverifiedFacilityAlerts.add(
                    "Missing supplier/party link at step: " + processNode.getProcessStep()
            );
        }
    }
}