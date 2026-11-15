package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.ProductPassport;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ProductPassportRepository extends JpaRepository<ProductPassport, UUID> {
    Optional<ProductPassport> findByPassportCode(String passportCode);
    Optional<ProductPassport> findByStyleCodeAndShipmentCode(String styleCode, String shipmentCode);
    Page<ProductPassport> findByBrandCode(String brandCode, Pageable pageable);
}