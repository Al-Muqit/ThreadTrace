package com.threadtrace.threadtrace.domain.repository;

import com.threadtrace.threadtrace.domain.entity.LotEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LotEventRepository extends JpaRepository<LotEvent, UUID> {
    List<LotEvent> findByLotIdOrderBySequenceNumberAsc(UUID lotId);
    Optional<LotEvent> findTopByLotIdOrderBySequenceNumberDesc(UUID lotId);
}