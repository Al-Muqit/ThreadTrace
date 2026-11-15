package com.threadtrace.threadtrace.service;

import com.threadtrace.threadtrace.config.ThreadTraceProperties;
import com.threadtrace.threadtrace.domain.entity.*;
import com.threadtrace.threadtrace.domain.enums.LotStatus;
import com.threadtrace.threadtrace.domain.repository.*;
import com.threadtrace.threadtrace.dto.SupplyChainDtos.*;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import com.threadtrace.threadtrace.exception.ResourceNotFoundException;
import com.threadtrace.threadtrace.pattern.state.LotStateMachine;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class SupplyChainService {

    private final PartyRepository partyRepository;
    private final FacilityRepository facilityRepository;
    private final LotRepository lotRepository;
    private final LotEventRepository lotEventRepository;
    private final LotLineageRepository lotLineageRepository;
    private final LotStateMachine stateMachine;
    private final MassBalanceService massBalanceService;
    private final HashChainService hashChainService;
    private final ThreadTraceProperties properties;

    @Transactional
    public PartyResponse registerParty(CreatePartyRequest req) {
        if (partyRepository.existsByCode(req.code())) {
            throw new DomainValidationException("Party code already exists: " + req.code());
        }
        Party party = Party.builder()
                .code(req.code())
                .name(req.name())
                .type(req.type())
                .country(req.country())
                .exactAddress(req.exactAddress())
                .workerCount(req.workerCount())
                .build();
        return toPartyResponse(partyRepository.save(party));
    }

    @Transactional(readOnly = true)
    public Page<PartyResponse> listParties(Pageable pageable) {
        return partyRepository.findAll(pageable).map(this::toPartyResponse);
    }

    @Transactional
    public FacilityResponse registerFacility(CreateFacilityRequest req) {
        if (facilityRepository.existsByFacilityCode(req.facilityCode())) {
            throw new DomainValidationException("Facility code already exists: " + req.facilityCode());
        }
        Party party = partyRepository.findByCode(req.partyCode())
                .orElseThrow(() -> new ResourceNotFoundException("Party not found: " + req.partyCode()));

        Facility facility = Facility.builder()
                .facilityCode(req.facilityCode())
                .name(req.name())
                .location(req.location())
                .productionLine(req.productionLine())
                .party(party)
                .build();
        return toFacilityResponse(facilityRepository.save(facility));
    }

    @Transactional(readOnly = true)
    public Page<FacilityResponse> listFacilities(Pageable pageable) {
        return facilityRepository.findAll(pageable).map(this::toFacilityResponse);
    }

    @Transactional
    public LotResponse createLot(CreateLotRequest req) {
        if (lotRepository.existsByLotCode(req.lotCode())) {
            throw new DomainValidationException("Lot code already exists: " + req.lotCode());
        }
        Facility facility = resolveFacility(req.facilityCode());

        Lot lot = Lot.builder()
                .lotCode(req.lotCode())
                .styleCode(req.styleCode())
                .brandCode(req.brandCode())
                .materialDescription(req.materialDescription())
                .quantity(req.quantity())
                .unit(req.unit())
                .organicPercentage(req.organicPercentage() != null ? req.organicPercentage() : 0.0)
                .recycledPercentage(req.recycledPercentage() != null ? req.recycledPercentage() : 0.0)
                .status(LotStatus.RECEIVED)
                .currentFacility(facility)
                .unitPriceUsd(req.unitPriceUsd())
                .build();
        lot = lotRepository.save(lot);

        appendHashedEvent(lot, facility, "RECEIVE", req.quantity(), req.quantity(),
                "Initial lot receipt recorded");
        return toLotResponse(lot);
    }

    @Transactional(readOnly = true)
    public Page<LotResponse> listLots(Pageable pageable) {
        return lotRepository.findAll(pageable).map(this::toLotResponse);
    }

    @Transactional
    @CacheEvict(value = "traceGraph", allEntries = true)
    public LotEventResponse recordEvent(String lotCode, RecordEventRequest req) {
        String step = req.eventType().toUpperCase();
        if (!"CORRECTION".equals(step) && !properties.getProcessSteps().contains(step)) {
            throw new DomainValidationException("Unsupported process step: " + step);
        }

        Lot lot = lotRepository.findByLotCode(lotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotCode));

        boolean strictBlock = req.strictBlock() == null || req.strictBlock();
        boolean validMass = massBalanceService.validateProcessMassBalance(
                step, req.inputQuantity(), req.outputQuantity(), strictBlock);

        LotStatus nextStatus = validMass
                ? stateMachine.nextStatus(lot.getStatus(), step)
                : stateMachine.nextStatus(lot.getStatus(), "QUARANTINE");

        Facility facility = req.facilityCode() != null
                ? resolveFacility(req.facilityCode())
                : lot.getCurrentFacility();

        lot.setStatus(nextStatus);
        lot.setQuantity(req.outputQuantity());
        lot.setUnit(req.unit());
        if (facility != null) {
            lot.setCurrentFacility(facility);
        }
        lotRepository.save(lot);

        String note = validMass
                ? req.notes()
                : "[FLAGGED: MASS BALANCE VIOLATION] " + (req.notes() != null ? req.notes() : "");

        LotEvent savedEvent = appendHashedEvent(
                lot, facility, step, req.inputQuantity(), req.outputQuantity(), note);
        return toEventResponse(savedEvent);
    }

    /**
     * Handles lot splits (1 -> N), merges (N -> 1), and multi-lot transformations (FR2, FR4).
     */
    @Transactional
    @CacheEvict(value = "traceGraph", allEntries = true)
    public List<LotResponse> transformLots(TransformLotRequest req) {
        String step = req.processStep().toUpperCase();
        Facility facility = resolveFacility(req.facilityCode());

        Map<Lot, Double> parentAllocations = new LinkedHashMap<>();
        double totalInputAllocated = 0.0;
        String brandCode = null;

        for (ParentInput p : req.parents()) {
            Lot parent = lotRepository.findByLotCode(p.parentLotCode())
                    .orElseThrow(() -> new ResourceNotFoundException("Parent lot not found: " + p.parentLotCode()));
            if (parent.getStatus() == LotStatus.QUARANTINED) {
                throw new DomainValidationException("Cannot transform quarantined lot: " + parent.getLotCode());
            }
            if (parent.getQuantity() < p.allocatedQuantity()) {
                throw new DomainValidationException("Insufficient quantity in parent lot: " + parent.getLotCode());
            }
            if (brandCode == null) {
                brandCode = parent.getBrandCode();
            } else if (!brandCode.equals(parent.getBrandCode())) {
                throw new DomainValidationException("Cannot merge lots belonging to different brands.");
            }
            parentAllocations.put(parent, p.allocatedQuantity());
            totalInputAllocated += p.allocatedQuantity();
        }

        double totalChildOutput = req.children().stream().mapToDouble(ChildOutput::quantity).sum();

        // Validate mass balance across split/merge (only when units match or on same scale)
        boolean sameUnits = parentAllocations.keySet().stream()
                .allMatch(p -> req.children().stream().allMatch(c -> c.unit() == p.getUnit()));
        if (sameUnits) {
            massBalanceService.validateProcessMassBalance(step, totalInputAllocated, totalChildOutput, true);
        }

        // Validate organic & recycled claim caps (FR4, QA2)
        massBalanceService.validateClaimRollup(parentAllocations, req.children());

        // Deduct from parents & record transformation event
        for (Map.Entry<Lot, Double> entry : parentAllocations.entrySet()) {
            Lot parent = entry.getKey();
            double used = entry.getValue();
            double remaining = parent.getQuantity() - used;
            parent.setQuantity(remaining);
            parent.setStatus(remaining == 0 ? LotStatus.COMPLETED : LotStatus.IN_PROCESS);
            lotRepository.save(parent);
            appendHashedEvent(parent, facility, step, used, remaining,
                    "Allocated " + used + " to child lots in " + step);
        }

        // Create child lots & record lineage
        List<LotResponse> createdChildren = new ArrayList<>();
        for (ChildOutput c : req.children()) {
            if (lotRepository.existsByLotCode(c.childLotCode())) {
                throw new DomainValidationException("Child lot code already exists: " + c.childLotCode());
            }
            Lot child = Lot.builder()
                    .lotCode(c.childLotCode())
                    .styleCode(c.styleCode())
                    .brandCode(brandCode)
                    .materialDescription(c.materialDescription())
                    .quantity(c.quantity())
                    .unit(c.unit())
                    .organicPercentage(c.organicPercentage() != null ? c.organicPercentage() : 0.0)
                    .recycledPercentage(c.recycledPercentage() != null ? c.recycledPercentage() : 0.0)
                    .status(LotStatus.IN_PROCESS)
                    .currentFacility(facility)
                    .unitPriceUsd(c.unitPriceUsd())
                    .build();
            child = lotRepository.save(child);
            appendHashedEvent(child, facility, "RECEIVE", c.quantity(), c.quantity(),
                    "Created via " + step + " transformation");

            for (Map.Entry<Lot, Double> entry : parentAllocations.entrySet()) {
                LotLineage lineage = LotLineage.builder()
                        .parentLot(entry.getKey())
                        .childLot(child)
                        .processStep(step)
                        .allocatedQuantity(entry.getValue())
                        .build();
                lotLineageRepository.save(lineage);
            }
            createdChildren.add(toLotResponse(child));
        }

        return createdChildren;
    }

    @Transactional(readOnly = true)
    public List<LotEventResponse> getLotEvents(String lotCode) {
        Lot lot = lotRepository.findByLotCode(lotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotCode));
        return lotEventRepository.findByLotIdOrderBySequenceNumberAsc(lot.getId())
                .stream()
                .map(this::toEventResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public HashChainService.ChainVerificationResult verifyLotIntegrity(String lotCode) {
        Lot lot = lotRepository.findByLotCode(lotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotCode));
        return hashChainService.verifyLotChain(lot.getId());
    }

    private LotEvent appendHashedEvent(Lot lot, Facility facility, String eventType,
                                       double inputQty, double outputQty, String notes) {
        Optional<LotEvent> lastOpt = lotEventRepository.findTopByLotIdOrderBySequenceNumberDesc(lot.getId());
        long nextSeq = lastOpt.map(e -> e.getSequenceNumber() + 1).orElse(1L);
        String prevHash = lastOpt.map(LotEvent::getEventHash).orElse(HashChainService.GENESIS_HASH);
        Instant now = Instant.now();

        String hash = hashChainService.computeHash(
                lot.getId(), nextSeq, eventType, inputQty, outputQty, now, prevHash);

        LotEvent event = LotEvent.builder()
                .lot(lot)
                .facility(facility)
                .sequenceNumber(nextSeq)
                .eventType(eventType)
                .inputQuantity(inputQty)
                .outputQuantity(outputQty)
                .unit(lot.getUnit())
                .notes(notes)
                .occurredAt(now)
                .previousHash(prevHash)
                .eventHash(hash)
                .build();
        return lotEventRepository.save(event);
    }

    private Facility resolveFacility(String facilityCode) {
        if (facilityCode == null || facilityCode.isBlank()) {
            return null;
        }
        return facilityRepository.findByFacilityCode(facilityCode)
                .orElseThrow(() -> new ResourceNotFoundException("Facility not found: " + facilityCode));
    }

    private PartyResponse toPartyResponse(Party p) {
        return new PartyResponse(p.getId(), p.getCode(), p.getName(), p.getType(),
                p.getCountry(), p.getExactAddress(), p.getWorkerCount());
    }

    private FacilityResponse toFacilityResponse(Facility f) {
        return new FacilityResponse(f.getId(), f.getFacilityCode(), f.getName(), f.getLocation(),
                f.getProductionLine(), f.getParty().getCode(), f.getParty().getName());
    }

    private LotResponse toLotResponse(Lot l) {
        return new LotResponse(l.getId(), l.getLotCode(), l.getStyleCode(), l.getBrandCode(),
                l.getMaterialDescription(), l.getQuantity(), l.getUnit(),
                l.getOrganicPercentage(), l.getRecycledPercentage(), l.getStatus(),
                l.getCurrentFacility() != null ? l.getCurrentFacility().getFacilityCode() : null,
                l.isOrphanFlagged());
    }

    private LotEventResponse toEventResponse(LotEvent e) {
        return new LotEventResponse(e.getId(), e.getSequenceNumber(), e.getEventType(),
                e.getInputQuantity(), e.getOutputQuantity(), e.getUnit(), e.getNotes(),
                e.getOccurredAt(), e.getPreviousHash(), e.getEventHash());
    }
}