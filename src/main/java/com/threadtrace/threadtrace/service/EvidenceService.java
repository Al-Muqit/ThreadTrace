package com.threadtrace.threadtrace.service;

import com.threadtrace.threadtrace.domain.entity.Evidence;
import com.threadtrace.threadtrace.domain.entity.Lot;
import com.threadtrace.threadtrace.domain.entity.Party;
import com.threadtrace.threadtrace.domain.repository.EvidenceRepository;
import com.threadtrace.threadtrace.domain.repository.LotRepository;
import com.threadtrace.threadtrace.domain.repository.PartyRepository;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import com.threadtrace.threadtrace.exception.ResourceNotFoundException;
import com.threadtrace.threadtrace.pattern.observer.CertificateAlertEvent;
import com.threadtrace.threadtrace.pattern.observer.CertificateObserver;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class EvidenceService {

    private final EvidenceRepository evidenceRepository;
    private final PartyRepository partyRepository;
    private final LotRepository lotRepository;
    private final List<CertificateObserver> observers;

    @Value("${threadtrace.certificate-expiry-warning-days:30}")
    private int certificateExpiryWarningDays;

    public record CreateEvidenceRequest(
            @NotBlank String certificateNumber,
            @NotBlank String certificateType,
            @NotBlank String issuer,
            @NotBlank String scope,
            @NotNull LocalDate validFrom,
            @NotNull LocalDate validUntil,
            @NotBlank String fileStoragePath,
            String partyCode,
            String lotCode
    ) {}

    public record EvidenceResponse(
            UUID id,
            String certificateNumber,
            String certificateType,
            String issuer,
            String scope,
            LocalDate validFrom,
            LocalDate validUntil,
            boolean currentlyValid,
            String partyCode,
            String lotCode
    ) {}

    @Transactional
    public EvidenceResponse registerEvidence(CreateEvidenceRequest req) {
        if (evidenceRepository.findByCertificateNumber(req.certificateNumber()).isPresent()) {
            throw new DomainValidationException("Certificate number already exists: " + req.certificateNumber());
        }
        if (req.validUntil().isBefore(req.validFrom())) {
            throw new DomainValidationException("validUntil date cannot be before validFrom date.");
        }

        Party party = null;
        if (req.partyCode() != null && !req.partyCode().isBlank()) {
            party = partyRepository.findByCode(req.partyCode())
                    .orElseThrow(() -> new ResourceNotFoundException("Party not found: " + req.partyCode()));
        }

        Lot lot = null;
        if (req.lotCode() != null && !req.lotCode().isBlank()) {
            lot = lotRepository.findByLotCode(req.lotCode())
                    .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + req.lotCode()));
        }

        Evidence evidence = Evidence.builder()
                .certificateNumber(req.certificateNumber())
                .certificateType(req.certificateType().toUpperCase())
                .issuer(req.issuer())
                .scope(req.scope())
                .validFrom(req.validFrom())
                .validUntil(req.validUntil())
                .fileStoragePath(req.fileStoragePath())
                .party(party)
                .lot(lot)
                .build();

        return toResponse(evidenceRepository.save(evidence));
    }

    @Transactional(readOnly = true)
    public List<EvidenceResponse> getByParty(String partyCode) {
        Party party = partyRepository.findByCode(partyCode)
                .orElseThrow(() -> new ResourceNotFoundException("Party not found: " + partyCode));
        return evidenceRepository.findByPartyId(party.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<EvidenceResponse> getByLot(String lotCode) {
        Lot lot = lotRepository.findByLotCode(lotCode)
                .orElseThrow(() -> new ResourceNotFoundException("Lot not found: " + lotCode));
        return evidenceRepository.findByLotId(lot.getId()).stream()
                .map(this::toResponse)
                .toList();
    }

    /**
     * Scans expiring (within configured days) and already expired certificates,
     * notifying all registered CertificateObservers (FR5).
     */
    @Transactional
    public List<CertificateAlertEvent> scanAndNotifyExpiries() {
        LocalDate today = LocalDate.now();
        LocalDate warningCutoff = today.plusDays(certificateExpiryWarningDays);

        List<CertificateAlertEvent> triggeredEvents = new ArrayList<>();

        // 1. Expiring soon (advance warning)
        List<Evidence> expiringSoon = evidenceRepository
                .findByValidUntilBetweenAndExpiryAlertSentFalse(today, warningCutoff);
        for (Evidence ev : expiringSoon) {
            ev.setExpiryAlertSent(true);
            evidenceRepository.save(ev);

            CertificateAlertEvent alert = buildAlert(ev, "EXPIRING_SOON");
            notifyObservers(alert);
            triggeredEvents.add(alert);
        }

        // 2. Already expired
        List<Evidence> expired = evidenceRepository.findByValidUntilBefore(today);
        for (Evidence ev : expired) {
            CertificateAlertEvent alert = buildAlert(ev, "EXPIRED");
            notifyObservers(alert);
            triggeredEvents.add(alert);
        }

        return triggeredEvents;
    }

    private void notifyObservers(CertificateAlertEvent event) {
        for (CertificateObserver observer : observers) {
            observer.onCertificateAlert(event);
        }
    }

    private CertificateAlertEvent buildAlert(Evidence ev, String type) {
        return new CertificateAlertEvent(
                ev.getId(),
                ev.getCertificateNumber(),
                ev.getCertificateType(),
                type,
                ev.getValidUntil(),
                ev.getParty() != null ? ev.getParty().getCode() : null,
                ev.getLot() != null ? ev.getLot().getLotCode() : null,
                Instant.now()
        );
    }

    private EvidenceResponse toResponse(Evidence ev) {
        return new EvidenceResponse(
                ev.getId(),
                ev.getCertificateNumber(),
                ev.getCertificateType(),
                ev.getIssuer(),
                ev.getScope(),
                ev.getValidFrom(),
                ev.getValidUntil(),
                ev.isValidOn(LocalDate.now()),
                ev.getParty() != null ? ev.getParty().getCode() : null,
                ev.getLot() != null ? ev.getLot().getLotCode() : null
        );
    }
}