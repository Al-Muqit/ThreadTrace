package com.threadtrace.threadtrace;

import com.threadtrace.threadtrace.domain.entity.Lot;
import com.threadtrace.threadtrace.domain.entity.LotEvent;
import com.threadtrace.threadtrace.domain.enums.LotStatus;
import com.threadtrace.threadtrace.domain.enums.PartyType;
import com.threadtrace.threadtrace.domain.enums.UnitType;
import com.threadtrace.threadtrace.domain.repository.LotEventRepository;
import com.threadtrace.threadtrace.domain.repository.LotRepository;
import com.threadtrace.threadtrace.dto.SupplyChainDtos.*;
import com.threadtrace.threadtrace.dto.TraceabilityDtos.TraceReportResponse;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import com.threadtrace.threadtrace.pattern.observer.CertificateAlertEvent;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService.IssuePassportRequest;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService.PassportViewResponse;
import com.threadtrace.threadtrace.service.*;
import com.threadtrace.threadtrace.service.BulkIngestionService.BulkIngestionReport;
import com.threadtrace.threadtrace.service.EvidenceService.CreateEvidenceRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ThreadTraceVerificationTest {

    @Autowired private SupplyChainService supplyChainService;
    @Autowired private TraceabilityService traceabilityService;
    @Autowired private EvidenceService evidenceService;
    @Autowired private PassportAccessService passportAccessService;
    @Autowired private BulkIngestionService bulkIngestionService;
    @Autowired private QrCodeService qrCodeService;
    @Autowired private LotRepository lotRepository;
    @Autowired private LotEventRepository lotEventRepository;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("FR1, FR2, FR4, QA2: Should enforce mass balance loss caps and organic claim rollup")
    void testMassBalanceAndClaimRollupValidation() {
        supplyChainService.registerParty(new CreatePartyRequest(
                "TEST-P1", "Test Mill", PartyType.SPINNING_MILL, "Bangladesh", "Dhaka", 300));
        supplyChainService.registerFacility(new CreateFacilityRequest(
                "TEST-F1", "Test Unit 1", "Dhaka", "Line 1", "TEST-P1"));

        // 50% organic, 50% conventional cotton (100 kg total -> max 50 kg certified organic)
        supplyChainService.createLot(new CreateLotRequest(
                "TEST-LOT-IN", "STY-T1", "ZARA", "50/50 Cotton Blend",
                100.0, UnitType.KG, 50.0, 0.0, "TEST-F1", new BigDecimal("3.00")));

        // 1. Over-claiming 80% organic on 95 kg output (76 kg > 50 kg input) must fail (FR4, QA2)
        assertThrows(DomainValidationException.class, () ->
                supplyChainService.transformLots(new TransformLotRequest(
                        "SPINNING", "TEST-F1",
                        List.of(new ParentInput("TEST-LOT-IN", 100.0)),
                        List.of(new ChildOutput("TEST-LOT-BAD", "STY-T1", "Overclaimed Yarn",
                                95.0, UnitType.KG, 80.0, 0.0, new BigDecimal("5.00")))
                ))
        );

        // 2. Excessive process loss (30% loss in SPINNING where max is 5%) must fail in strict mode
        assertThrows(DomainValidationException.class, () ->
                supplyChainService.recordEvent("TEST-LOT-IN", new RecordEventRequest(
                        "SPINNING", 100.0, 70.0, UnitType.KG, "TEST-F1", "Excess waste", true))
        );

        // 3. Valid transformation within loss & organic limits succeeds
        List<LotResponse> children = supplyChainService.transformLots(new TransformLotRequest(
                "SPINNING", "TEST-F1",
                List.of(new ParentInput("TEST-LOT-IN", 100.0)),
                List.of(new ChildOutput("TEST-LOT-OK", "STY-T1", "Verified 50% Organic Yarn",
                        96.0, UnitType.KG, 50.0, 0.0, new BigDecimal("4.50")))
        ));
        assertEquals(1, children.size());
        assertEquals(LotStatus.IN_PROCESS, children.get(0).status());
    }

    @Test
    @DisplayName("FR3, FR6, QA1: Composite + Visitor + Strategy trace & environmental footprint under 2s")
    void testTraceabilityCompositeVisitorAndStrategyFootprint() {
        // Uses seeded demo garment lot LOT-GAR-400
        TraceReportResponse ecoReport = traceabilityService.traceBackward("LOT-GAR-400", "ECO_CERTIFIED");
        TraceReportResponse stdReport = traceabilityService.traceBackward("LOT-GAR-400", "STANDARD");

        assertNotNull(ecoReport.traceTree());
        assertTrue(ecoReport.auditSummary().totalLotsVisited() >= 4);
        assertTrue(ecoReport.queryExecutionMs() < 2000, "Trace query must complete within 2 seconds (QA1)");

        // Eco-certified strategy must yield lower water & CO2e than standard strategy (FR6)
        assertTrue(ecoReport.environmentalFootprint().totalCo2eKg() < stdReport.environmentalFootprint().totalCo2eKg());
        assertTrue(ecoReport.environmentalFootprint().totalWaterLiters() < stdReport.environmentalFootprint().totalWaterLiters());
    }

    @Test
    @DisplayName("FR7, FR8, QA3: Proxy enforces public redaction & cross-brand isolation + ZXing QR generation")
    void testProxySelectiveDisclosureAndQrGeneration() {
        // 1. Public Consumer (no auth) -> pricing & exact factory address redacted (FR8)
        SecurityContextHolder.clearContext();
        PassportViewResponse publicView = passportAccessService.getPassportView("DPP-2026-001", null);
        assertEquals("PUBLIC_CONSUMER_REDACTED", publicView.accessTier());
        assertTrue(publicView.confidentialPricingUsd().contains("REDACTED"));
        assertTrue(publicView.confidentialFacilityDetails().contains("REDACTED"));

        // 2. Owner Brand (brand_zara) -> sees full confidential pricing & factory details (FR8)
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("brand_zara", "zara123",
                        List.of(new SimpleGrantedAuthority("ROLE_BRAND"))));
        PassportViewResponse zaraView = passportAccessService.getPassportView("DPP-2026-001", null);
        assertEquals("BRAND_OWNER_ACCESS", zaraView.accessTier());
        assertTrue(zaraView.confidentialPricingUsd().contains("14.50"));

        // 3. Competitor Brand (brand_hm) -> blocked from Zara's private passport data (QA3)
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("brand_hm", "hm123",
                        List.of(new SimpleGrantedAuthority("ROLE_BRAND"))));
        assertThrows(DomainValidationException.class, () ->
                passportAccessService.getPassportView("DPP-2026-001", null));

        // 4. ZXing QR Code PNG generation (FR7, C4)
        byte[] qrPng = qrCodeService.generateQrPng("http://localhost:8080/passport/DPP-2026-001", 200, 200);
        assertNotNull(qrPng);
        assertTrue(qrPng.length > 100);
    }

    @Test
    @DisplayName("FR5, FR7: Observer pattern detects expired certificates and auto-bumps passport version")
    void testCertificateExpiryObserverAndAutoRecertification() {
        int initialVersions = passportAccessService.listPassportVersions("DPP-2026-001").size();

        // Register an already-expired certificate linked to LOT-GAR-400
        evidenceService.registerEvidence(new CreateEvidenceRequest(
                "GRS-EXPIRED-999", "GRS", "Textile Exchange", "Recycled Claim",
                LocalDate.now().minusYears(1), LocalDate.now().minusDays(2),
                "/vault/certs/expired.pdf", "SUP-RMG-01", "LOT-GAR-400"));

        List<CertificateAlertEvent> alerts = evidenceService.scanAndNotifyExpiries();
        assertFalse(alerts.isEmpty());

        // Observer should have auto-bumped passport version (v1 -> v2) with revocation notice
        List<Integer> updatedVersions = passportAccessService.listPassportVersions("DPP-2026-001");
        assertEquals(initialVersions + 1, updatedVersions.size());

        PassportViewResponse latest = passportAccessService.getPassportView("DPP-2026-001", null);
        assertTrue(latest.validCertificationsJson().contains("REVOKED_CERT:GRS-EXPIRED-999"));
    }

    @Test
    @DisplayName("FR9, FR3: Adapter pattern ingests CSV batches, flags orphan lots, and isolates bad rows")
    void testCsvBulkIngestionAdapterAndOrphanFlagging() {
        String csvContent = String.join("\n",
                "RECORD_TYPE,CODE,SECONDARY_CODE,NAME_OR_DESC,BRAND_CODE,TYPE_OR_STEP,LOCATION_OR_COUNTRY,INPUT_QTY,OUTPUT_QTY,UNIT,ORGANIC_PCT,RECYCLED_PCT,FACILITY_CODE,UNIT_PRICE_USD",
                "LOT,LOT-BATCH-901,STY-B9,Recycled Poly Mesh,ZARA,,,300,300,KG,0,100,FAC-DYE-01,5.10",
                "LINEAGE,LOT-BATCH-901,NON-EXISTENT-PARENT,,,KNITTING,,300,,,,,,",
                "LOT,BAD-ROW-MISSING-FIELDS,,,,,,,,,,,,"
        );

        MockMultipartFile file = new MockMultipartFile(
                "file", "erp_export.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8));

        BulkIngestionReport report = bulkIngestionService.ingestFile(file);
        assertEquals("CsvErpImportAdapter", report.adapterUsed());
        assertEquals(3, report.totalRowsParsed());
        assertEquals(2, report.succeededRows());
        assertEquals(1, report.failedRows());
        assertEquals(1, report.orphanLotsFlagged());

        Lot orphanLot = lotRepository.findByLotCode("LOT-BATCH-901").orElseThrow();
        assertTrue(orphanLot.isOrphanFlagged());
    }

    @Test
    @DisplayName("FR10, QA2: SHA-256 hash-chain detects silent database tampering")
    void testSha256HashChainTamperDetection() {
        assertTrue(supplyChainService.verifyLotIntegrity("LOT-RAW-100").valid());

        Lot rawLot = lotRepository.findByLotCode("LOT-RAW-100").orElseThrow();
        List<LotEvent> events = lotEventRepository.findByLotIdOrderBySequenceNumberAsc(rawLot.getId());
        assertFalse(events.isEmpty());

        // Simulate silent DB tampering on first event's output quantity
        LotEvent first = events.get(0);
        first.setOutputQuantity(99999.0);
        lotEventRepository.saveAndFlush(first);

        HashChainService.ChainVerificationResult checkAfterTamper =
                supplyChainService.verifyLotIntegrity("LOT-RAW-100");
        assertFalse(checkAfterTamper.valid(), "Hash-chain must detect unauthorized record modification");
    }
}