package com.threadtrace.threadtrace.pattern.proxy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

public interface PassportAccessService {

    record IssuePassportRequest(
            String passportCode,
            String lotCode,
            String careAndRepairGuidance,
            String endOfLifeGuidance,
            Map<String, String> customFields
    ) {}

    record PassportViewResponse(
            String passportCode,
            String styleCode,
            String brandCode,
            String lotCode,
            int versionNumber,
            String accessTier,
            String fibreComposition,
            String originStepsJson,
            String validCertificationsJson,
            String careAndRepairGuidance,
            String endOfLifeGuidance,
            double totalWaterLiters,
            double totalEnergyKwh,
            double totalCo2eKg,
            String customFieldsJson,
            String confidentialPricingUsd,
            String confidentialFacilityDetails,
            String integrityProofHash,
            boolean chainVerified,
            Instant generatedAt
    ) {}

    PassportViewResponse issueOrUpdatePassport(IssuePassportRequest request);

    PassportViewResponse getPassportView(String passportCode, Integer versionNumber);

    List<Integer> listPassportVersions(String passportCode);
}