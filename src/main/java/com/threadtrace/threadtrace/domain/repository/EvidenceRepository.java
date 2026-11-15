package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.Evidence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EvidenceRepository extends JpaRepository<Evidence, UUID> {
    Optional<Evidence> findByCertificateNumber(String certificateNumber);
    List<Evidence> findByPartyId(UUID partyId);
    List<Evidence> findByLotId(UUID lotId);
    List<Evidence> findByValidUntilBetweenAndExpiryAlertSentFalse(LocalDate start, LocalDate end);
    List<Evidence> findByValidUntilBefore(LocalDate date);
}