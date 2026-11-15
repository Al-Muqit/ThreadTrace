package com.threadtrace.threadtrace.pattern.state;

import com.threadtrace.threadtrace.domain.enums.LotStatus;

public interface LotState {
    LotStatus status();
    LotStatus transition(String eventType);
}