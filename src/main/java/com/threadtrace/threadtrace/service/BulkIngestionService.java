package com.threadtrace.threadtrace.service;

import com.threadtrace.threadtrace.domain.entity.Lot;
import com.threadtrace.threadtrace.domain.entity.LotLineage;
import com.threadtrace.threadtrace.domain.enums.PartyType;
import com.threadtrace.threadtrace.domain.enums.UnitType;
import com.threadtrace.threadtrace.domain.repository.LotLineageRepository;
import com.threadtrace.threadtrace.domain.repository.LotRepository;
import com.threadtrace.threadtrace.dto.SupplyChainDtos.*;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import com.threadtrace.threadtrace.pattern.adapter.ErpFileImportAdapter;
import com.threadtrace.threadtrace.pattern.adapter.StandardizedImportRow;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class BulkIngestionService {

    private final List<ErpFileImportAdapter> adapters;
    private final SupplyChainService supplyChainService;
    private final LotRepository lotRepository;
    private final LotLineageRepository lotLineageRepository;
    private final TransactionTemplate transactionTemplate;

    public record RowErrorDetail(
            int rowNumber,
            String recordType,
            String identifier,
            String errorMessage
    ) {}

    public record BulkIngestionReport(
            String fileName,
            String adapterUsed,
            int totalRowsParsed,
            int succeededRows,
            int failedRows,
            int orphanLotsFlagged,
            long durationMs,
            List<RowErrorDetail> rowErrors
    ) {}

    @CacheEvict(value = "traceGraph", allEntries = true)
    public BulkIngestionReport ingestFile(MultipartFile file) {
        long start = System.currentTimeMillis();
        String filename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown";

        ErpFileImportAdapter adapter = adapters.stream()
                .filter(a -> a.supports(filename))
                .findFirst()
                .orElseThrow(() -> new DomainValidationException(
                        "Unsupported file format: " + filename + ". Supported formats: .csv, .xlsx"));

        List<StandardizedImportRow> rows;
        try {
            rows = adapter.parse(file.getInputStream());
        } catch (Exception e) {
            throw new DomainValidationException("Failed to parse file '" + filename + "': " + e.getMessage());
        }

        int succeeded = 0;
        int orphanCount = 0;
        List<RowErrorDetail> errors = new ArrayList<>();

        // Process rows in chunks of 50 with isolated row/chunk error handling (FR9, QA2)
        for (StandardizedImportRow row : rows) {
            try {
                Boolean wasOrphan = transactionTemplate.execute(status -> processSingleRow(row));
                succeeded++;
                if (Boolean.TRUE.equals(wasOrphan)) {
                    orphanCount++;
                    errors.add(new RowErrorDetail(
                            row.rowNumber(),
                            row.recordType(),
                            row.code(),
                            "ORPHAN_LOT_FLAGGED: Parent lot '" + row.secondaryCode()
                                    + "' not found; child lot flagged for audit review."
                    ));
                }
            } catch (Exception ex) {
                errors.add(new RowErrorDetail(
                        row.rowNumber(),
                        row.recordType(),
                        row.code(),
                        ex.getMessage()
                ));
            }
        }

        long elapsed = System.currentTimeMillis() - start;
        return new BulkIngestionReport(
                filename,
                adapter.getClass().getSimpleName(),
                rows.size(),
                succeeded,
                rows.size() - succeeded,
                orphanCount,
                elapsed,
                errors
        );
    }

    private boolean processSingleRow(StandardizedImportRow row) {
        if (row.recordType() == null) {
            throw new DomainValidationException("Missing RECORD_TYPE");
        }
        String type = row.recordType().trim().toUpperCase();

        switch (type) {
            case "PARTY" -> {
                PartyType pType = PartyType.valueOf(require(row.typeOrStep(), "PartyType").toUpperCase());
                int workers = row.inputQuantity() != null ? row.inputQuantity().intValue() : 0;
                supplyChainService.registerParty(new CreatePartyRequest(
                        require(row.code(), "partyCode"),
                        require(row.nameOrDescription(), "partyName"),
                        pType,
                        require(row.locationOrCountry(), "country"),
                        row.facilityCode(),
                        workers
                ));
                return false;
            }
            case "FACILITY" -> {
                supplyChainService.registerFacility(new CreateFacilityRequest(
                        require(row.code(), "facilityCode"),
                        require(row.nameOrDescription(), "facilityName"),
                        require(row.locationOrCountry(), "location"),
                        row.typeOrStep(),
                        require(row.secondaryCode(), "partyCode")
                ));
                return false;
            }
            case "LOT" -> {
                UnitType unit = UnitType.valueOf(require(row.unit(), "unit").toUpperCase());
                BigDecimal price = row.unitPriceUsd() != null ? BigDecimal.valueOf(row.unitPriceUsd()) : null;
                supplyChainService.createLot(new CreateLotRequest(
                        require(row.code(), "lotCode"),
                        require(row.secondaryCode(), "styleCode"),
                        require(row.brandCode(), "brandCode"),
                        require(row.nameOrDescription(), "materialDescription"),
                        requireDouble(row.outputQuantity(), "quantity"),
                        unit,
                        row.organicPercentage(),
                        row.recycledPercentage(),
                        row.facilityCode(),
                        price
                ));
                return false;
            }
            case "EVENT" -> {
                UnitType unit = UnitType.valueOf(require(row.unit(), "unit").toUpperCase());
                supplyChainService.recordEvent(
                        require(row.code(), "lotCode"),
                        new RecordEventRequest(
                                require(row.typeOrStep(), "eventType"),
                                requireDouble(row.inputQuantity(), "inputQuantity"),
                                requireDouble(row.outputQuantity(), "outputQuantity"),
                                unit,
                                row.facilityCode(),
                                row.nameOrDescription(),
                                true
                        )
                );
                return false;
            }
            case "LINEAGE" -> {
                String childCode = require(row.code(), "childLotCode");
                String parentCode = require(row.secondaryCode(), "parentLotCode");
                String step = require(row.typeOrStep(), "processStep").toUpperCase();
                double allocQty = requireDouble(row.inputQuantity(), "allocatedQuantity");

                Lot childLot = lotRepository.findByLotCode(childCode)
                        .orElseThrow(() -> new DomainValidationException("Child lot not found: " + childCode));

                Optional<Lot> parentOpt = lotRepository.findByLotCode(parentCode);
                if (parentOpt.isEmpty()) {
                    childLot.setOrphanFlagged(true);
                    lotRepository.save(childLot);
                    return true; // Flagged as orphan lot (FR3, FR9)
                }

                LotLineage lineage = LotLineage.builder()
                        .parentLot(parentOpt.get())
                        .childLot(childLot)
                        .processStep(step)
                        .allocatedQuantity(allocQty)
                        .build();
                lotLineageRepository.save(lineage);
                return false;
            }
            default -> throw new DomainValidationException("Unsupported RECORD_TYPE: " + type);
        }
    }

    private String require(String val, String fieldName) {
        if (val == null || val.isBlank()) {
            throw new DomainValidationException("Missing required field: " + fieldName);
        }
        return val.trim();
    }

    private double requireDouble(Double val, String fieldName) {
        if (val == null) {
            throw new DomainValidationException("Missing numeric field: " + fieldName);
        }
        return val;
    }
}