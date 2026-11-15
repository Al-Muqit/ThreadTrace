package com.threadtrace.threadtrace.pattern.observer;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Slf4j
@Component
public class ComplianceAuditLoggerObserver implements CertificateObserver {

    private final List<CertificateAlertEvent> alertHistory = new CopyOnWriteArrayList<>();

    @Override
    public void onCertificateAlert(CertificateAlertEvent event) {
        alertHistory.add(event);
        log.warn("[COMPLIANCE ALERT - {}] Certificate {} ({}) validUntil={} | Party={} | Lot={}",
                event.alertType(),
                event.certificateNumber(),
                event.certificateType(),
                event.validUntil(),
                event.partyCode(),
                event.lotCode());
    }

    public List<CertificateAlertEvent> getAlertHistory() {
        return Collections.unmodifiableList(alertHistory);
    }
}