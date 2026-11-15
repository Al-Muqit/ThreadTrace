package com.threadtrace.threadtrace.pattern.adapter;

public record StandardizedImportRow(
        int rowNumber,
        String recordType,        // PARTY, FACILITY, LOT, EVENT, LINEAGE
        String code,              // partyCode, facilityCode, lotCode, or childLotCode
        String secondaryCode,     // parentLotCode (for LINEAGE) or partyCode (for FACILITY) or styleCode (for LOT)
        String nameOrDescription, // name, materialDescription, or notes
        String brandCode,
        String typeOrStep,        // PartyType, processStep, or productionLine
        String locationOrCountry,
        Double inputQuantity,
        Double outputQuantity,
        String unit,
        Double organicPercentage,
        Double recycledPercentage,
        String facilityCode,
        Double unitPriceUsd
) {}