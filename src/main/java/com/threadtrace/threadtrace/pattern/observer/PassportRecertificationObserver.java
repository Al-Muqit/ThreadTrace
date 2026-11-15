package com.threadtrace.threadtrace.pattern.observer;

import com.threadtrace.threadtrace.domain.entity.PassportVersion;
import com.threadtrace.threadtrace.domain.entity.ProductPassport;
import com.threadtrace.threadtrace.domain.repository.PassportVersionRepository;
import com.threadtrace.threadtrace.domain.repository.ProductPassportRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class PassportRecertificationObserver implements CertificateObserver {

    private final ProductPassportRepository passportRepository;
    private final PassportVersionRepository versionRepository;

    @Override
    @Transactional
    public void onCertificateAlert(CertificateAlertEvent event) {
        if (!"EXPIRED".equals(event.alertType()) || event.lotCode() == null) {
            return;
        }

        List<ProductPassport> affectedPassports = passportRepository.findAll().stream()
                .filter(p -> p.getFinalLot().getLotCode().equals(event.lotCode()))
                .toList();

        for (ProductPassport passport : affectedPassports) {
            versionRepository.findByPassportIdAndVersionNumber(
                    passport.getId(), passport.getCurrentVersion()
            ).ifPresent(latestVersion -> {
                String revocationNote = "REVOKED_CERT:" + event.certificateNumber();
                if (latestVersion.getValidCertificationsJson().contains(revocationNote)) {
                    return; // Already bumped for this expired certificate
                }

                int nextVersionNum = passport.getCurrentVersion() + 1;
                String updatedCerts = latestVersion.getValidCertificationsJson()
                        + " | [" + revocationNote + " expired on " + event.validUntil() + " - Re-issuance required]";

                PassportVersion newVersion = PassportVersion.builder()
                        .passport(passport)
                        .versionNumber(nextVersionNum)
                        .fibreComposition(latestVersion.getFibreComposition())
                        .originStepsJson(latestVersion.getOriginStepsJson())
                        .validCertificationsJson(updatedCerts)
                        .careAndRepairGuidance(latestVersion.getCareAndRepairGuidance())
                        .endOfLifeGuidance(latestVersion.getEndOfLifeGuidance())
                        .totalWaterLiters(latestVersion.getTotalWaterLiters())
                        .totalEnergyKwh(latestVersion.getTotalEnergyKwh())
                        .totalCo2eKg(latestVersion.getTotalCo2eKg())
                        .customFieldsJson(latestVersion.getCustomFieldsJson())
                        .integrityProofHash(latestVersion.getIntegrityProofHash())
                        .build();

                versionRepository.save(newVersion);
                passport.setCurrentVersion(nextVersionNum);
                passport.setUpdatedAt(Instant.now());
                passportRepository.save(passport);

                log.info("Auto-bumped Digital Product Passport {} to v{} due to expired certificate {}",
                        passport.getPassportCode(), nextVersionNum, event.certificateNumber());
            });
        }
    }
}