package com.threadtrace.threadtrace.pattern.strategy;

import java.io.Serializable;

public interface EnvironmentalImpactStrategy {

    String strategyName();

    StepImpact calculateStepImpact(String processStep,
                                   double quantityKg,
                                   double organicPercentage,
                                   double recycledPercentage);

    record StepImpact(
            double waterLiters,
            double energyKwh,
            double co2eKg
    ) implements Serializable {}
}