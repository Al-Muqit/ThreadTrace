package com.threadtrace.threadtrace.pattern.strategy;

import org.springframework.stereotype.Component;

import java.util.Map;

@Component("STANDARD")
public class StandardEmissionStrategy implements EnvironmentalImpactStrategy {

    // Standard textile industry emission factors per unit/kg processed
    private static final Map<String, double[]> FACTORS = Map.of(
            "GINNING",  new double[]{120.0, 1.8, 1.1},   // [waterLiters, energyKwh, co2eKg]
            "SPINNING", new double[]{45.0,  3.5, 2.4},
            "KNITTING", new double[]{30.0,  2.1, 1.5},
            "WEAVING",  new double[]{35.0,  2.4, 1.7},
            "DYEING",   new double[]{180.0, 4.8, 3.6},
            "WASHING",  new double[]{140.0, 2.2, 1.6},
            "CUT",      new double[]{5.0,   0.6, 0.4},
            "SEW",      new double[]{8.0,   1.2, 0.9},
            "FINISH",   new double[]{40.0,  1.5, 1.1}
    );

    @Override
    public String strategyName() {
        return "STANDARD";
    }

    @Override
    public StepImpact calculateStepImpact(String processStep,
                                          double quantityKg,
                                          double organicPercentage,
                                          double recycledPercentage) {
        double[] base = FACTORS.getOrDefault(processStep.toUpperCase(), new double[]{10.0, 1.0, 0.7});
        double water = base[0] * quantityKg;
        double energy = base[1] * quantityKg;
        double co2e = base[2] * quantityKg;
        return new StepImpact(round(water), round(energy), round(co2e));
    }

    private double round(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}