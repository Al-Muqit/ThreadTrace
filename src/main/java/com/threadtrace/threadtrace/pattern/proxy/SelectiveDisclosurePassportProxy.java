package com.threadtrace.threadtrace.pattern.proxy;

import com.threadtrace.threadtrace.exception.DomainValidationException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Primary
public class SelectiveDisclosurePassportProxy implements PassportAccessService {

    private final PassportAccessService realService;

    public SelectiveDisclosurePassportProxy(@Qualifier("realPassportService") PassportAccessService realService) {
        this.realService = realService;
    }

    @Override
    public PassportViewResponse issueOrUpdatePassport(IssuePassportRequest request) {
        return realService.issueOrUpdatePassport(request);
    }

    @Override
    public PassportViewResponse getPassportView(String passportCode, Integer versionNumber) {
        PassportViewResponse full = realService.getPassportView(passportCode, versionNumber);
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getPrincipal())) {
            return redactForPublicConsumer(full);
        }

        Set<String> roles = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        if (roles.contains("ROLE_AUDITOR") || roles.contains("ROLE_OPERATOR")) {
            return full;
        }

        if (roles.contains("ROLE_BRAND")) {
            // Tenant/Brand isolation check (QA3): brand_zara -> ZARA, brand_hm -> HM
            String username = auth.getName().toUpperCase();
            String expectedBrandPrefix = "BRAND_" + full.brandCode().toUpperCase();
            if (!username.equals(expectedBrandPrefix)) {
                throw new DomainValidationException(
                        "Cross-brand confidential access denied (QA3): User '" + auth.getName()
                                + "' is not authorized to view private supplier pricing for brand " + full.brandCode());
            }
            return new PassportViewResponse(
                    full.passportCode(), full.styleCode(), full.brandCode(), full.lotCode(),
                    full.versionNumber(), "BRAND_OWNER_ACCESS",
                    full.fibreComposition(), full.originStepsJson(), full.validCertificationsJson(),
                    full.careAndRepairGuidance(), full.endOfLifeGuidance(),
                    full.totalWaterLiters(), full.totalEnergyKwh(), full.totalCo2eKg(),
                    full.customFieldsJson(), full.confidentialPricingUsd(), full.confidentialFacilityDetails(),
                    full.integrityProofHash(), full.chainVerified(), full.generatedAt()
            );
        }

        return redactForPublicConsumer(full);
    }

    @Override
    public List<Integer> listPassportVersions(String passportCode) {
        return realService.listPassportVersions(passportCode);
    }

    private PassportViewResponse redactForPublicConsumer(PassportViewResponse full) {
        return new PassportViewResponse(
                full.passportCode(),
                full.styleCode(),
                full.brandCode(),
                full.lotCode(),
                full.versionNumber(),
                "PUBLIC_CONSUMER_REDACTED",
                full.fibreComposition(),
                full.originStepsJson(),
                full.validCertificationsJson(),
                full.careAndRepairGuidance(),
                full.endOfLifeGuidance(),
                full.totalWaterLiters(),
                full.totalEnergyKwh(),
                full.totalCo2eKg(),
                "{}",
                "[REDACTED - Confidential Commercial Pricing]",
                "[REDACTED - Exact Factory Street Address Protected]",
                full.integrityProofHash(),
                full.chainVerified(),
                full.generatedAt()
        );
    }
}