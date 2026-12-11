package com.opscore.eomp.workorders;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class WorkOrderStateMachine {
    private static final Map<WorkOrderStatus, Set<WorkOrderStatus>> TRANSITIONS = transitions();

    private WorkOrderStateMachine() {
    }

    public static boolean allows(WorkOrderStatus from, WorkOrderStatus to) {
        return TRANSITIONS.getOrDefault(from, Set.of()).contains(to);
    }

    private static Map<WorkOrderStatus, Set<WorkOrderStatus>> transitions() {
        EnumMap<WorkOrderStatus, Set<WorkOrderStatus>> transitions = new EnumMap<>(WorkOrderStatus.class);
        transitions.put(WorkOrderStatus.OPEN, EnumSet.of(WorkOrderStatus.ASSIGNED, WorkOrderStatus.CANCELLED));
        transitions.put(
                WorkOrderStatus.ASSIGNED,
                EnumSet.of(WorkOrderStatus.OPEN, WorkOrderStatus.IN_PROGRESS, WorkOrderStatus.CANCELLED));
        transitions.put(
                WorkOrderStatus.IN_PROGRESS,
                EnumSet.of(WorkOrderStatus.PENDING_VERIFICATION, WorkOrderStatus.CANCELLED));
        transitions.put(
                WorkOrderStatus.PENDING_VERIFICATION,
                EnumSet.of(WorkOrderStatus.COMPLETED, WorkOrderStatus.IN_PROGRESS));
        return Map.copyOf(transitions);
    }
}
