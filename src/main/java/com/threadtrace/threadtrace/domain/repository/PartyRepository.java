package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.Party;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PartyRepository extends JpaRepository<Party, UUID> {
    Optional<Party> findByCode(String code);
    boolean existsByCode(String code);
}