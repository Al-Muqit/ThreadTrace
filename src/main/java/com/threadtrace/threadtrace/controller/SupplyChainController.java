package com.threadtrace.threadtrace.controller;

import com.threadtrace.threadtrace.dto.SupplyChainDtos.*;
import com.threadtrace.threadtrace.service.HashChainService;
import com.threadtrace.threadtrace.service.SupplyChainService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class SupplyChainController {

    private final SupplyChainService supplyChainService;

    @PostMapping("/parties")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OPERATOR')")
    public PartyResponse createParty(@Valid @RequestBody CreatePartyRequest request) {
        return supplyChainService.registerParty(request);
    }

    @GetMapping("/parties")
    public Page<PartyResponse> listParties(Pageable pageable) {
        return supplyChainService.listParties(pageable);
    }

    @PostMapping("/facilities")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OPERATOR')")
    public FacilityResponse createFacility(@Valid @RequestBody CreateFacilityRequest request) {
        return supplyChainService.registerFacility(request);
    }

    @GetMapping("/facilities")
    public Page<FacilityResponse> listFacilities(Pageable pageable) {
        return supplyChainService.listFacilities(pageable);
    }

    @PostMapping("/lots")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OPERATOR')")
    public LotResponse createLot(@Valid @RequestBody CreateLotRequest request) {
        return supplyChainService.createLot(request);
    }

    @GetMapping("/lots")
    public Page<LotResponse> listLots(Pageable pageable) {
        return supplyChainService.listLots(pageable);
    }

    @PostMapping("/lots/{lotCode}/events")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OPERATOR')")
    public LotEventResponse recordLotEvent(@PathVariable String lotCode,
                                           @Valid @RequestBody RecordEventRequest request) {
        return supplyChainService.recordEvent(lotCode, request);
    }

    @GetMapping("/lots/{lotCode}/events")
    public List<LotEventResponse> getLotEvents(@PathVariable String lotCode) {
        return supplyChainService.getLotEvents(lotCode);
    }

    @PostMapping("/lots/transform")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OPERATOR')")
    public List<LotResponse> transformLots(@Valid @RequestBody TransformLotRequest request) {
        return supplyChainService.transformLots(request);
    }

    @GetMapping("/lots/{lotCode}/verify")
    public HashChainService.ChainVerificationResult verifyLotHashChain(@PathVariable String lotCode) {
        return supplyChainService.verifyLotIntegrity(lotCode);
    }
}