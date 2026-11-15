package com.threadtrace.threadtrace.service;

import com.threadtrace.threadtrace.domain.entity.LotEvent;
import com.threadtrace.threadtrace.domain.repository.LotEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class HashChainService {

    public static final String GENESIS_HASH = "0".repeat(64);
    private final LotEventRepository lotEventRepository;

    public String computeHash(UUID lotId,
                              long sequenceNumber,
                              String eventType,
                              double inputQuantity,
                              double outputQuantity,
                              Instant occurredAt,
                              String previousHash) {
        Instant truncatedTime = occurredAt.truncatedTo(ChronoUnit.MILLIS);
        String payload = String.format(
                Locale.US,
                "%s|%d|%s|%.4f|%.4f|%s|%s",
                lotId,
                sequenceNumber,
                eventType.toUpperCase(),
                inputQuantity,
                outputQuantity,
                truncatedTime,
                previousHash
        );
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }

    public ChainVerificationResult verifyLotChain(UUID lotId) {
        List<LotEvent> events = lotEventRepository.findByLotIdOrderBySequenceNumberAsc(lotId);
        if (events.isEmpty()) {
            return new ChainVerificationResult(lotId, true, 0, GENESIS_HASH, "No events recorded for lot.");
        }

        String expectedPrevHash = GENESIS_HASH;
        long expectedSequence = 1L;

        for (LotEvent event : events) {
            if (event.getSequenceNumber() != expectedSequence) {
                return new ChainVerificationResult(
                        lotId, false, events.size(), event.getEventHash(),
                        "Sequence gap or tampering detected at sequence " + event.getSequenceNumber()
                );
            }
            if (!expectedPrevHash.equals(event.getPreviousHash())) {
                return new ChainVerificationResult(
                        lotId, false, events.size(), event.getEventHash(),
                        "Broken previousHash link at sequence " + event.getSequenceNumber()
                );
            }
            String recalculated = computeHash(
                    lotId,
                    event.getSequenceNumber(),
                    event.getEventType(),
                    event.getInputQuantity(),
                    event.getOutputQuantity(),
                    event.getOccurredAt(),
                    event.getPreviousHash()
            );
            if (!recalculated.equals(event.getEventHash())) {
                return new ChainVerificationResult(
                        lotId, false, events.size(), event.getEventHash(),
                        "Tampered event data detected at sequence " + event.getSequenceNumber()
                );
            }
            expectedPrevHash = event.getEventHash();
            expectedSequence++;
        }

        return new ChainVerificationResult(
                lotId, true, events.size(), expectedPrevHash,
                "All " + events.size() + " events verified intact."
        );
    }

    public record ChainVerificationResult(
            UUID lotId,
            boolean valid,
            int totalEvents,
            String latestHash,
            String message
    ) {}
}