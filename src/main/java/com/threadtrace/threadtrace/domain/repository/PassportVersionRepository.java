package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.PassportVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PassportVersionRepository extends JpaRepository<PassportVersion, UUID> {
    Optional<PassportVersion> findByPassportIdAndVersionNumber(UUID passportId, Integer versionNumber);
    List<PassportVersion> findByPassportIdOrderByVersionNumberDesc(UUID passportId);
}