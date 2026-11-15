package com.threadtrace.threadtrace.pattern.visitor;

import com.threadtrace.threadtrace.pattern.composite.LotCompositeNode;
import com.threadtrace.threadtrace.pattern.composite.ProcessLeafNode;

public interface TraceVisitor {
    void visit(LotCompositeNode lotNode);
    void visit(ProcessLeafNode processNode);
}