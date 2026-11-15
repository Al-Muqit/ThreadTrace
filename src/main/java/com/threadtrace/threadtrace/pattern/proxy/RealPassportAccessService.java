package com.threadtrace.threadtrace.pattern.proxy;

import com.threadtrace.threadtrace.domain.entity.Evidence;
import com.threadtrace.threadtrace.domain.entity.Lot;
import com.threadtrace.threadtrace.domain.entity.PassportVersion;
import com.threadtrace.threadtrace.domain.entity.ProductPassport;
import com.threadtrace.threadtrace.domain.repository.EvidenceRepository;
import com.threadtrace.threadtrace.domain.repository.LotRepository;
import com.threadtrace.threadtrace.domain.repository.PassportVersionRepository;
import com.threadtrace.threadtrace.domain.repository.ProductPassportRepository;
import com.threadtrace.threadtrace.dto.TraceabilityDtos.TraceReportResponse;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import com.threadtrace.threadtrace.exception.ResourceNotFoundException;
import com.threadtrace.threadtrace.pattern.builder.DigitalProductPassportBuilder;
import com.threadtrace.threadtrace.service.HashChainService;
import com.threadtrace.threadtrace.service.TraceabilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service("realPassportService")
@RequiredArgsConstructor
public class RealPassportAccessService implements PassportAccessService {

    private final ProductPassportRepository passportRepository;
    private final PassportVersionRepository versionRepository;
    private final LotRepository lotRepository;
    private final EvidenceRepository evidenceRepository;
    private final TraceabilityService traceabilityService;
    private final HashChainService hashChainService;

    @Override
    @Transactional
    public PassportViewResponse issueOrUpdatePassport(IssuePassportRequest request) {
        Lot lot = lotRepository.findByLotCode(request.lotCode())
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + request.lotCode()));

        HashChainService.ChainVerificationResult chainCheck = hashChainService.verifyLotChain(lot.getId());
        if (!chainCheck.valid()) {
            throw new DomainValidationException("Cannot issue passport for tampered lot: " + chainCheck.message());
        }

        ProductPassport passport = passportRepository.findByPassportCode(request.passportCode())
                .orElseGet(() -> ProductPassport.builder()
                        .passportCode(request.passportCode())
                        .styleCode(lot.getStyleCode())
                        .shipmentCode("SHIP-" + lot.getLotCode())
                        .brandCode(lot.getBrandCode())
                        .finalLot(lot)
                        .currentVersion(0)
                        .build());

        int nextVersion = passport.getCurrentVersion() + 1;
        passport.setCurrentVersion(nextVersion);
        passport.setUpdatedAt(Instant.now());
        passport = passportRepository.save(passport);

        TraceReportResponse trace = traceabilityService.traceBackward(lot.getLotCode(), "ECO_CERTIFIED");

        DigitalProductPassportBuilder builder = new DigitalProductPassportBuilder()
                .forPassport(passport, nextVersion)
                .withFibreComposition(lot.getOrganicPercentage(), lot.getRecycledPercentage(), lot.getMaterialDescription())
                .withCareAndRepair(request.careAndRepairGuidance(), request.endOfLifeGuidance())
                .withEnvironmentalFootprint(
                        trace.environmentalFootprint().totalWaterLiters(),
                        trace.environmentalFootprint().totalEnergyKwh(),
                        trace.environmentalFootprint().totalCo2eKg()
                )
                .withIntegrityProof(chainCheck.latestHash());

        for (String party : trace.auditSummary().involvedParties()) {
            builder.addOriginStep("Verified Supplier/Facility Partner: " + party);
        }

        List<Evidence> evidences = evidenceRepository.findByLotId(lot.getId());
        for (Evidence ev : evidences) {
            if (ev.isValidOn(LocalDate.now())) {
                builder.addValidCertification(ev.getCertificateType() + " #" + ev.getCertificateNumber() + " (" + ev.getIssuer() + ")");
            }
        }

        if (request.customFields() != null) {
            request.customFields().forEach(builder::addCustomField);
        }

        PassportVersion savedVersion = versionRepository.save(builder.build());
        return mapFullView(passport, savedVersion, chainCheck.valid());
    }

    @Override
    @Transactional(readOnly = true)
    public PassportViewResponse getPassportView(String passportCode, Integer versionNumber) {
        ProductPassport passport = passportRepository.findByPassportCode(passportCode)
                .orElseThrow(() -> new ResourceNotFoundException("Digital Product Passport not found: " + passportCode));

        int targetVersion = (versionNumber != null) ? versionNumber : passport.getCurrentVersion();
        PassportVersion version = versionRepository.findByPassportIdAndVersionNumber(passport.getId(), targetVersion)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Passport version v" + targetVersion + " not found for " + passportCode));

        boolean chainValid = hashChainService.verifyLotChain(passport.getFinalLot().getId()).valid();
        return mapFullView(passport, version, chainValid);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> listPassportVersions(String passportCode) {
        ProductPassport passport = passportRepository.findByPassportCode(passportCode)
                .orElseThrow(() -> new ResourceNotFoundException("Digital Product Passport not found: " + passportCode));

        return versionRepository.findAll().stream()
                .filter(v -> v.getPassport().getId().equals(passport.getId()))
                .map(PassportVersion::getVersionNumber)
                .sorted(Comparator.naturalOrder())
                .toList();
    }

    private PassportViewResponse mapFullView(ProductPassport passport, PassportVersion v, boolean chainValid) {
        Lot lot = passport.getFinalLot();
        String priceInfo = lot.getUnitPriceUsd() != null ? "$" + lot.getUnitPriceUsd() + " / " + lot.getUnit() : "N/A";
        String facilityInfo = (lot.getCurrentFacility() != null)
                ? lot.getCurrentFacility().getName() + " (" + lot.getCurrentFacility().getLocation() + ", Exact: "
                + lot.getCurrentFacility().getParty().getExactAddress() + ")"
                : "Not Assigned";

        return new PassportViewResponse(
                passport.getPassportCode(),
                lot.getStyleCode(),
                lot.getBrandCode(),
                lot.getLotCode(),
                v.getVersionNumber(),
                "FULL_UNREDACTED_ACCESS",
                v.getFibreComposition(),
                v.getOriginStepsJson(),
                v.getValidCertificationsJson(),
                v.getCareAndRepairGuidance(),
                v.getEndOfLifeGuidance(),
                v.getTotalWaterLiters(),
                v.getTotalEnergyKwh(),
                v.getTotalCo2eKg(),
                v.getCustomFieldsJson(),
                priceInfo,
                facilityInfo,
                v.getIntegrityProofHash(),
                chainValid,
                v.getCreatedAt()
        );
    }
}