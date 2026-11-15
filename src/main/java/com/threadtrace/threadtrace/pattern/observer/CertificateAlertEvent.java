package com.threadtrace.threadtrace.pattern.observer;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record CertificateAlertEvent(
        UUID evidenceId,
        String certificateNumber,
        String certificateType,
        String alertType, // EXPIRING_SOON, EXPIRED
        LocalDate validUntil,
        String partyCode,
        String lotCode,
        Instant detectedAt
) {}