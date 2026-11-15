package com.threadtrace.threadtrace.service;

import com.threadtrace.threadtrace.config.ThreadTraceProperties;
import com.threadtrace.threadtrace.domain.entity.Lot;
import com.threadtrace.threadtrace.dto.SupplyChainDtos.ChildOutput;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class MassBalanceService {

    private final ThreadTraceProperties properties;

    /**
     * Validates process loss against configured thresholds (FR4).
     * Returns true if valid, false if violation occurred in flag-only mode.
     */
    public boolean validateProcessMassBalance(String processStep,
                                              double inputQuantity,
                                              double outputQuantity,
                                              boolean strictBlock) {
        String step = processStep.toUpperCase();
        if ("RECEIVE".equals(step) || "CORRECTION".equals(step)) {
            return true;
        }

        if (outputQuantity > inputQuantity + 0.0001) {
            throw new DomainValidationException(
                    String.format("Mass balance violation in %s: output (%.2f) cannot exceed input (%.2f).",
                            step, outputQuantity, inputQuantity));
        }

        Double maxAllowedLossPct = properties.getMaxLossPercentage().getOrDefault(step, 5.0);
        double actualLossPct = inputQuantity > 0
                ? ((inputQuantity - outputQuantity) / inputQuantity) * 100.0
                : 0.0;

        if (actualLossPct > maxAllowedLossPct + 0.01) {
            String msg = String.format(
                    "Mass balance violation in %s: actual loss %.2f%% exceeds allowed limit %.2f%%.",
                    step, actualLossPct, maxAllowedLossPct);
            if (strictBlock) {
                throw new DomainValidationException(msg);
            }
            return false;
        }
        return true;
    }

    /**
     * Validates that organic and recycled content claims in child lots never exceed
     * the certified weighted input from parent lots (FR4, QA2).
     */
    public void validateClaimRollup(Map<Lot, Double> allocatedParentInputs, List<ChildOutput> children) {
        double totalCertifiedOrganicMass = 0.0;
        double totalCertifiedRecycledMass = 0.0;

        for (Map.Entry<Lot, Double> entry : allocatedParentInputs.entrySet()) {
            Lot parent = entry.getKey();
            double qty = entry.getValue();
            totalCertifiedOrganicMass += qty * (parent.getOrganicPercentage() / 100.0);
            totalCertifiedRecycledMass += qty * (parent.getRecycledPercentage() / 100.0);
        }

        double claimedOrganicMass = 0.0;
        double claimedRecycledMass = 0.0;

        for (ChildOutput child : children) {
            double orgPct = child.organicPercentage() != null ? child.organicPercentage() : 0.0;
            double recPct = child.recycledPercentage() != null ? child.recycledPercentage() : 0.0;
            if (orgPct + recPct > 100.0) {
                throw new DomainValidationException(
                        "Combined organic and recycled percentage cannot exceed 100% for lot " + child.childLotCode());
            }
            claimedOrganicMass += child.quantity() * (orgPct / 100.0);
            claimedRecycledMass += child.quantity() * (recPct / 100.0);
        }

        if (claimedOrganicMass > totalCertifiedOrganicMass + 0.01) {
            throw new DomainValidationException(String.format(
                    "Over-claimed organic content: claimed %.2f units exceeds certified parent input %.2f units.",
                    claimedOrganicMass, totalCertifiedOrganicMass));
        }

        if (claimedRecycledMass > totalCertifiedRecycledMass + 0.01) {
            throw new DomainValidationException(String.format(
                    "Over-claimed recycled content: claimed %.2f units exceeds certified parent input %.2f units.",
                    claimedRecycledMass, totalCertifiedRecycledMass));
        }
    }
}