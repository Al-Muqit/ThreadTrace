package com.threadtrace.threadtrace.pattern.composite;

import com.threadtrace.threadtrace.pattern.visitor.TraceVisitor;
import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Builder
public class LotCompositeNode implements TraceComponent {

    private final String lotCode;
    private final String materialDescription;
    private final String brandCode;
    private final double organicPercentage;
    private final double recycledPercentage;
    private final boolean orphanFlagged;
    private final int depth;

    @Builder.Default
    private final List<TraceComponent> children = new ArrayList<>();

    public void addComponent(TraceComponent component) {
        children.add(component);
    }

    @Override
    public String getCode() {
        return lotCode;
    }

    @Override
    public String getLabel() {
        return lotCode + " (" + materialDescription + ")";
    }

    @Override
    public void accept(TraceVisitor visitor) {
        visitor.visit(this);
        for (TraceComponent child : children) {
            child.accept(visitor);
        }
    }
}