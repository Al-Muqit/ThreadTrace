package com.threadtrace.threadtrace.config;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
@Validated
@Configuration
@ConfigurationProperties(prefix = "threadtrace")
public class ThreadTraceProperties {

    @NotEmpty
    private List<String> processSteps = new ArrayList<>();

    @NotEmpty
    private List<String> certificateTypes = new ArrayList<>();

    @NotNull
    private Map<String, Double> maxLossPercentage = new HashMap<>();

    @NotNull
    private Map<String, EmissionFactor> emissionFactors = new HashMap<>();

    @NotEmpty
    private List<String> customPassportFields = new ArrayList<>();

    @Data
    public static class EmissionFactor {
        private double waterLitersPerKg;
        private double energyKwhPerKg;
        private double co2eKgPerKg;
    }
}