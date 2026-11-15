package com.threadtrace.threadtrace.pattern.state;

import com.threadtrace.threadtrace.domain.enums.LotStatus;
import com.threadtrace.threadtrace.exception.DomainValidationException;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;

@Component
public class LotStateMachine {

    private final Map<LotStatus, LotState> states = new EnumMap<>(LotStatus.class);

    public LotStateMachine() {
        states.put(LotStatus.RECEIVED, new ReceivedState());
        states.put(LotStatus.IN_PROCESS, new InProcessState());
        states.put(LotStatus.QUARANTINED, new QuarantinedState());
        states.put(LotStatus.COMPLETED, new CompletedState());
        states.put(LotStatus.SHIPPED, new ShippedState());
    }

    public LotStatus nextStatus(LotStatus currentStatus, String eventType) {
        LotState state = states.get(currentStatus);
        if (state == null) {
            throw new DomainValidationException("Unsupported lot status: " + currentStatus);
        }
        return state.transition(eventType.toUpperCase());
    }

    private static class ReceivedState implements LotState {
        @Override
        public LotStatus status() {
            return LotStatus.RECEIVED;
        }

        @Override
        public LotStatus transition(String eventType) {
            return switch (eventType) {
                case "RECEIVE", "CORRECTION" -> LotStatus.RECEIVED;
                case "CUT", "SEW", "WASH", "DYE", "FINISH" -> LotStatus.IN_PROCESS;
                case "PACK" -> LotStatus.COMPLETED;
                case "QUARANTINE" -> LotStatus.QUARANTINED;
                default -> throw new DomainValidationException(
                        "Cannot apply event '" + eventType + "' while lot is in RECEIVED state.");
            };
        }
    }

    private static class InProcessState implements LotState {
        @Override
        public LotStatus status() {
            return LotStatus.IN_PROCESS;
        }

        @Override
        public LotStatus transition(String eventType) {
            return switch (eventType) {
                case "CUT", "SEW", "WASH", "DYE", "FINISH", "CORRECTION" -> LotStatus.IN_PROCESS;
                case "PACK" -> LotStatus.COMPLETED;
                case "QUARANTINE" -> LotStatus.QUARANTINED;
                default -> throw new DomainValidationException(
                        "Cannot apply event '" + eventType + "' while lot is in IN_PROCESS state. Pack the lot first.");
            };
        }
    }

    private static class QuarantinedState implements LotState {
        @Override
        public LotStatus status() {
            return LotStatus.QUARANTINED;
        }

        @Override
        public LotStatus transition(String eventType) {
            if ("CORRECTION".equals(eventType)) {
                return LotStatus.IN_PROCESS;
            }
            throw new DomainValidationException(
                    "Lot is QUARANTINED due to a mass-balance or quality violation. Submit a CORRECTION event first.");
        }
    }

    private static class CompletedState implements LotState {
        @Override
        public LotStatus status() {
            return LotStatus.COMPLETED;
        }

        @Override
        public LotStatus transition(String eventType) {
            return switch (eventType) {
                case "SHIP" -> LotStatus.SHIPPED;
                case "QUARANTINE" -> LotStatus.QUARANTINED;
                case "CORRECTION" -> LotStatus.COMPLETED;
                default -> throw new DomainValidationException(
                        "Lot is already COMPLETED; only SHIP, QUARANTINE, or CORRECTION events are allowed.");
            };
        }
    }

    private static class ShippedState implements LotState {
        @Override
        public LotStatus status() {
            return LotStatus.SHIPPED;
        }

        @Override
        public LotStatus transition(String eventType) {
            if ("CORRECTION".equals(eventType)) {
                return LotStatus.SHIPPED;
            }
            throw new DomainValidationException(
                    "Lot is already SHIPPED; only an immutable CORRECTION event can be appended.");
        }
    }
}