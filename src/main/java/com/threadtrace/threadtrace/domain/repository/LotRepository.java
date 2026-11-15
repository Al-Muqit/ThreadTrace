package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.Lot;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface LotRepository extends JpaRepository<Lot, UUID> {
    Optional<Lot> findByLotCode(String lotCode);
    boolean existsByLotCode(String lotCode);
    Page<Lot> findByBrandCode(String brandCode, Pageable pageable);
    Page<Lot> findByStyleCode(String styleCode, Pageable pageable);
}