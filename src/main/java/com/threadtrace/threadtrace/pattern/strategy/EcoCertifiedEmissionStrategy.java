package com.threadtrace.threadtrace.pattern.strategy;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("ECO_CERTIFIED")
@RequiredArgsConstructor
public class EcoCertifiedEmissionStrategy implements EnvironmentalImpactStrategy {

    private final StandardEmissionStrategy standardStrategy;

    @Override
    public String strategyName() {
        return "ECO_CERTIFIED";
    }

    @Override
    public StepImpact calculateStepImpact(String processStep,
                                          double quantityKg,
                                          double organicPercentage,
                                          double recycledPercentage) {
        StepImpact base = standardStrategy.calculateStepImpact(
                processStep, quantityKg, organicPercentage, recycledPercentage);

        // Organic reduces water up to 40%; Recycled reduces energy & CO2e up to 35%
        double waterDiscount = 1.0 - (0.40 * (organicPercentage / 100.0));
        double carbonDiscount = 1.0 - (0.35 * ((organicPercentage + recycledPercentage) / 200.0));

        return new StepImpact(
                round(base.waterLiters() * waterDiscount),
                round(base.energyKwh() * carbonDiscount),
                round(base.co2eKg() * carbonDiscount)
        );
    }

    private double round(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}