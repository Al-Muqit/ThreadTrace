package com.threadtrace.threadtrace.pattern.composite;

import com.threadtrace.threadtrace.pattern.visitor.TraceVisitor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class ProcessLeafNode implements TraceComponent {

    private final String processStep;
    private final String facilityName;
    private final String partyName;
    private final double allocatedQuantity;

    @Override
    public String getCode() {
        return processStep;
    }

    @Override
    public String getLabel() {
        return processStep + " at " + (facilityName != null ? facilityName : "Unknown Facility");
    }

    @Override
    public void accept(TraceVisitor visitor) {
        visitor.visit(this);
    }
}