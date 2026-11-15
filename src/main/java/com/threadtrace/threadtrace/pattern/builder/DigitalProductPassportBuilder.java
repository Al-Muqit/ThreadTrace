package com.threadtrace.threadtrace.pattern.builder;

import com.threadtrace.threadtrace.domain.entity.PassportVersion;
import com.threadtrace.threadtrace.domain.entity.ProductPassport;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class DigitalProductPassportBuilder {

    private ProductPassport passport;
    private int versionNumber = 1;
    private String fibreComposition = "";
    private final List<String> originSteps = new ArrayList<>();
    private final List<String> validCertifications = new ArrayList<>();
    private String careAndRepairGuidance = "Machine wash cold (30C), line dry, repair tears promptly to extend garment life.";
    private String endOfLifeGuidance = "100% recyclable textile fiber. Return to authorized brand take-back bin.";
    private double totalWaterLiters = 0.0;
    private double totalEnergyKwh = 0.0;
    private double totalCo2eKg = 0.0;
    private final Map<String, String> customFields = new LinkedHashMap<>();
    private String integrityProofHash = "";

    public DigitalProductPassportBuilder forPassport(ProductPassport passport, int versionNumber) {
        this.passport = passport;
        this.versionNumber = versionNumber;
        return this;
    }

    public DigitalProductPassportBuilder withFibreComposition(double organicPct, double recycledPct, String materialDesc) {
        double conventionalPct = Math.max(0.0, 100.0 - organicPct - recycledPct);
        this.fibreComposition = String.format(
                "%s (Organic: %.1f%%, Recycled: %.1f%%, Conventional: %.1f%%)",
                materialDesc, organicPct, recycledPct, conventionalPct
        );
        return this;
    }

    public DigitalProductPassportBuilder addOriginStep(String stepSummary) {
        if (stepSummary != null && !stepSummary.isBlank()) {
            this.originSteps.add(stepSummary);
        }
        return this;
    }

    public DigitalProductPassportBuilder addValidCertification(String certSummary) {
        if (certSummary != null && !certSummary.isBlank()) {
            this.validCertifications.add(certSummary);
        }
        return this;
    }

    public DigitalProductPassportBuilder withCareAndRepair(String careGuidance, String endOfLifeGuidance) {
        if (careGuidance != null && !careGuidance.isBlank()) {
            this.careAndRepairGuidance = careGuidance;
        }
        if (endOfLifeGuidance != null && !endOfLifeGuidance.isBlank()) {
            this.endOfLifeGuidance = endOfLifeGuidance;
        }
        return this;
    }

    public DigitalProductPassportBuilder withEnvironmentalFootprint(double waterLiters, double energyKwh, double co2eKg) {
        this.totalWaterLiters = waterLiters;
        this.totalEnergyKwh = energyKwh;
        this.totalCo2eKg = co2eKg;
        return this;
    }

    public DigitalProductPassportBuilder addCustomField(String key, String value) {
        if (key != null && !key.isBlank() && value != null) {
            this.customFields.put(key, value);
        }
        return this;
    }

    public DigitalProductPassportBuilder withIntegrityProof(String hash) {
        this.integrityProofHash = hash;
        return this;
    }

    public PassportVersion build() {
        String originJson = originSteps.isEmpty()
                ? "[\"Direct verified lot origin\"]"
                : "[" + originSteps.stream().map(s -> "\"" + escape(s) + "\"").collect(Collectors.joining(", ")) + "]";

        String certsJson = validCertifications.isEmpty()
                ? "[]"
                : "[" + validCertifications.stream().map(s -> "\"" + escape(s) + "\"").collect(Collectors.joining(", ")) + "]";

        String customJson = customFields.isEmpty()
                ? "{}"
                : "{" + customFields.entrySet().stream()
                .map(e -> "\"" + escape(e.getKey()) + "\": \"" + escape(e.getValue()) + "\"")
                .collect(Collectors.joining(", ")) + "}";

        return PassportVersion.builder()
                .passport(passport)
                .versionNumber(versionNumber)
                .fibreComposition(fibreComposition)
                .originStepsJson(originJson)
                .validCertificationsJson(certsJson)
                .careAndRepairGuidance(careAndRepairGuidance)
                .endOfLifeGuidance(endOfLifeGuidance)
                .totalWaterLiters(totalWaterLiters)
                .totalEnergyKwh(totalEnergyKwh)
                .totalCo2eKg(totalCo2eKg)
                .customFieldsJson(customJson)
                .integrityProofHash(integrityProofHash)
                .build();
    }

    private String escape(String raw) {
        return raw.replace("\"", "'");
    }
}