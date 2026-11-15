package com.threadtrace.threadtrace.controller;

import com.threadtrace.threadtrace.pattern.observer.CertificateAlertEvent;
import com.threadtrace.threadtrace.pattern.observer.ComplianceAuditLoggerObserver;
import com.threadtrace.threadtrace.service.EvidenceService;
import com.threadtrace.threadtrace.service.EvidenceService.CreateEvidenceRequest;
import com.threadtrace.threadtrace.service.EvidenceService.EvidenceResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/evidences")
@RequiredArgsConstructor
public class EvidenceController {

    private final EvidenceService evidenceService;
    private final ComplianceAuditLoggerObserver auditLoggerObserver;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('OPERATOR')")
    public EvidenceResponse uploadEvidence(@Valid @RequestBody CreateEvidenceRequest request) {
        return evidenceService.registerEvidence(request);
    }

    @GetMapping("/party/{partyCode}")
    public List<EvidenceResponse> getPartyEvidences(@PathVariable String partyCode) {
        return evidenceService.getByParty(partyCode);
    }

    @GetMapping("/lot/{lotCode}")
    public List<EvidenceResponse> getLotEvidences(@PathVariable String lotCode) {
        return evidenceService.getByLot(lotCode);
    }

    @PostMapping("/scan-expiries")
    @PreAuthorize("hasAnyRole('OPERATOR', 'AUDITOR')")
    public List<CertificateAlertEvent> triggerExpiryScan() {
        return evidenceService.scanAndNotifyExpiries();
    }

    @GetMapping("/alerts")
    public List<CertificateAlertEvent> getComplianceAlerts() {
        return auditLoggerObserver.getAlertHistory();
    }
}