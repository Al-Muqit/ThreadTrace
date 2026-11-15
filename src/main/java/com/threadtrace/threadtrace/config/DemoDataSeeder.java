package com.threadtrace.threadtrace.config;

import com.threadtrace.threadtrace.domain.enums.PartyType;
import com.threadtrace.threadtrace.domain.enums.UnitType;
import com.threadtrace.threadtrace.domain.repository.*;
import com.threadtrace.threadtrace.dto.SupplyChainDtos.*;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService;
import com.threadtrace.threadtrace.pattern.proxy.PassportAccessService.IssuePassportRequest;
import com.threadtrace.threadtrace.service.EvidenceService;
import com.threadtrace.threadtrace.service.EvidenceService.CreateEvidenceRequest;
import com.threadtrace.threadtrace.service.SupplyChainService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class DemoDataSeeder implements ApplicationRunner {

    private final PartyRepository partyRepository;
    private final FacilityRepository facilityRepository;
    private final LotRepository lotRepository;
    private final EvidenceRepository evidenceRepository;
    private final ProductPassportRepository passportRepository;
    private final SupplyChainService supplyChainService;
    private final EvidenceService evidenceService;
    private final PassportAccessService passportAccessService;

    @Override
    public void run(ApplicationArguments args) {
        log.info("Ensuring ThreadTrace textile supply chain demo data is present...");

        PartyType farmType = resolvePartyType(PartyType.SPINNING_MILL, "FARM", "GIN");
        PartyType dyeType = resolvePartyType(PartyType.GARMENT_FACTORY, "DYE", "FABRIC", "KNIT");
        UnitType pieceUnit = resolveUnitType(UnitType.KG, "PC", "PIECE", "UNIT");

        // 1. Register Supply Chain Parties (FR1)
        if (!partyRepository.existsByCode("SUP-COT-01")) {
            supplyChainService.registerParty(new CreatePartyRequest(
                    "SUP-COT-01", "Vidarbha Organic Cotton Growers Coop", farmType,
                    "India", "Plot 14, Wardha Agro Zone, Maharashtra", 420));
        }
        if (!partyRepository.existsByCode("SUP-SPIN-01")) {
            supplyChainService.registerParty(new CreatePartyRequest(
                    "SUP-SPIN-01", "GreenYarn Spinning Mills Ltd.", PartyType.SPINNING_MILL,
                    "Bangladesh", "Plot 42, BSCIC Industrial Estate, Gazipur", 850));
        }
        if (!partyRepository.existsByCode("SUP-DYE-01")) {
            supplyChainService.registerParty(new CreatePartyRequest(
                    "SUP-DYE-01", "EcoKnit & Dyeing Complex Ltd.", dyeType,
                    "Bangladesh", "Sector 7, Meghna Industrial Park, Narayanganj", 1120));
        }
        if (!partyRepository.existsByCode("SUP-RMG-01")) {
            supplyChainService.registerParty(new CreatePartyRequest(
                    "SUP-RMG-01", "ThreadCraft Apparels & Garments Ltd.", PartyType.GARMENT_FACTORY,
                    "Bangladesh", "Holding 108, Ashulia Export Corridor, Savar, Dhaka", 2400));
        }

        // 2. Register Facilities (FR1)
        if (!facilityRepository.existsByFacilityCode("FAC-SPIN-01")) {
            supplyChainService.registerFacility(new CreateFacilityRequest(
                    "FAC-SPIN-01", "GreenYarn Ring-Spinning Unit A", "Gazipur, Bangladesh",
                    "Line-03 Combed Ring Spinning", "SUP-SPIN-01"));
        }
        if (!facilityRepository.existsByFacilityCode("FAC-DYE-01")) {
            supplyChainService.registerFacility(new CreateFacilityRequest(
                    "FAC-DYE-01", "EcoKnit Closed-Loop Dyeing Plant", "Narayanganj, Bangladesh",
                    "Zero-Discharge Jet Dyeing Bay 2", "SUP-DYE-01"));
        }
        if (!facilityRepository.existsByFacilityCode("FAC-RMG-01")) {
            supplyChainService.registerFacility(new CreateFacilityRequest(
                    "FAC-RMG-01", "ThreadCraft Sustainable Sewing Floor", "Ashulia, Dhaka, Bangladesh",
                    "Automated Cutting & Sewing Line 12", "SUP-RMG-01"));
        }

        // 3. Create & Transform Lots if not yet present (FR2, FR10)
        if (!lotRepository.existsByLotCode("LOT-RAW-100")) {
            supplyChainService.createLot(new CreateLotRequest(
                    "LOT-RAW-100", "STY-2026-HOODIE", "ZARA",
                    "100% GOTS Certified Organic Long-Staple Raw Cotton",
                    1000.0, UnitType.KG, 100.0, 0.0, "FAC-SPIN-01", new BigDecimal("2.40")));
        }

        if (!lotRepository.existsByLotCode("LOT-YARN-200")) {
            supplyChainService.transformLots(new TransformLotRequest(
                    "SPINNING", "FAC-SPIN-01",
                    List.of(new ParentInput("LOT-RAW-100", 1000.0)),
                    List.of(new ChildOutput("LOT-YARN-200", "STY-2026-HOODIE",
                            "30s Combed Organic Cotton Yarn", 960.0, UnitType.KG,
                            100.0, 0.0, new BigDecimal("4.85")))
            ));
        }

        if (!lotRepository.existsByLotCode("LOT-FAB-300")) {
            supplyChainService.transformLots(new TransformLotRequest(
                    "DYEING", "FAC-DYE-01",
                    List.of(new ParentInput("LOT-YARN-200", 960.0)),
                    List.of(new ChildOutput("LOT-FAB-300", "STY-2026-HOODIE",
                            "Organic Heavyweight French Terry Fabric (Botanical Indigo)", 930.0, UnitType.KG,
                            100.0, 0.0, new BigDecimal("7.90")))
            ));
        }

        if (!lotRepository.existsByLotCode("LOT-GAR-400")) {
            supplyChainService.transformLots(new TransformLotRequest(
                    "SEW", "FAC-RMG-01",
                    List.of(new ParentInput("LOT-FAB-300", 930.0)),
                    List.of(new ChildOutput("LOT-GAR-400", "STY-2026-HOODIE",
                            "Zara Join Life 100% Organic Cotton Heavyweight Hoodie", 450.0, pieceUnit,
                            100.0, 0.0, new BigDecimal("14.50")))
            ));
        }

        // 4. Register Compliance Certificates / Evidences (FR5)
        if (evidenceRepository.findByCertificateNumber("GOTS-BD-2026-9941").isEmpty()) {
            evidenceService.registerEvidence(new CreateEvidenceRequest(
                    "GOTS-BD-2026-9941", "GOTS", "Control Union Certifications",
                    "Organic Textile Processing & Chain of Custody",
                    LocalDate.now().minusMonths(4), LocalDate.now().plusMonths(8),
                    "/vault/certs/gots-bd-2026-9941.pdf", "SUP-RMG-01", "LOT-GAR-400"));
        }

        if (evidenceRepository.findByCertificateNumber("OEKO-TEX-2026-3310").isEmpty()) {
            evidenceService.registerEvidence(new CreateEvidenceRequest(
                    "OEKO-TEX-2026-3310", "OEKO_TEX_100", "Hohenstein Textile Testing Institute",
                    "Standard 100 Class I Chemical Safety Compliance",
                    LocalDate.now().minusMonths(11), LocalDate.now().plusDays(15),
                    "/vault/certs/oeko-tex-2026-3310.pdf", "SUP-DYE-01", "LOT-GAR-400"));
        }

        // 5. Issue Initial Digital Product Passport v1 (FR7)
        if (passportRepository.findByPassportCode("DPP-2026-001").isEmpty()) {
            passportAccessService.issueOrUpdatePassport(new IssuePassportRequest(
                    "DPP-2026-001",
                    "LOT-GAR-400",
                    "Machine wash cold at 30C inside-out. Reshape while damp and dry flat in shade.",
                    "Eligible for Zara Pre-Owned repair program or 100% mechanical cotton fiber recycling.",
                    Map.of("season", "AW-2026", "batchOriginCountry", "Bangladesh", "complianceStandard", "EU-ESPR-2026")
            ));
        }

        log.info("Demo seeding verified! Default Passport ready: DPP-2026-001 (Lot: LOT-GAR-400)");
    }

    private PartyType resolvePartyType(PartyType fallback, String... keywords) {
        return Arrays.stream(PartyType.values())
                .filter(v -> Arrays.stream(keywords).anyMatch(k -> v.name().contains(k)))
                .findFirst()
                .orElse(fallback);
    }

    private UnitType resolveUnitType(UnitType fallback, String... keywords) {
        return Arrays.stream(UnitType.values())
                .filter(v -> Arrays.stream(keywords).anyMatch(k -> v.name().contains(k)))
                .findFirst()
                .orElse(fallback);
    }
}