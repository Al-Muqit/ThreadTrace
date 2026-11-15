package com.threadtrace.threadtrace.pattern.composite;

import com.threadtrace.threadtrace.pattern.visitor.TraceVisitor;

public interface TraceComponent {
    String getCode();
    String getLabel();
    void accept(TraceVisitor visitor);
}