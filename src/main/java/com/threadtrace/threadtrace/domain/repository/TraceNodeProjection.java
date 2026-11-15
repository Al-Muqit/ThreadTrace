package com.threadtrace.threadtrace.domain.repository;

import java.util.UUID;

public interface TraceNodeProjection {
    Integer getDepth();
    UUID getParentLotId();
    String getParentLotCode();
    UUID getChildLotId();
    String getChildLotCode();
    String getProcessStep();
    Double getAllocatedQuantity();
    String getMaterialDescription();
    String getBrandCode();
    Double getOrganicPercentage();
    Double getRecycledPercentage();
    String getFacilityName();
    String getPartyName();
}