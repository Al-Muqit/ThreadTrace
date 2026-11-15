package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.Facility;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface FacilityRepository extends JpaRepository<Facility, UUID> {
    Optional<Facility> findByFacilityCode(String facilityCode);
    boolean existsByFacilityCode(String facilityCode);
    Page<Facility> findByPartyId(UUID partyId, Pageable pageable);
}