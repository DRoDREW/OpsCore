package com.opscore.eomp.workorders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class WorkOrderStateMachineTests {
    @Test
    void allowsOnlyDefinedWorkflowTransitions() {
        assertTrue(WorkOrderStateMachine.allows(WorkOrderStatus.OPEN, WorkOrderStatus.ASSIGNED));
        assertTrue(WorkOrderStateMachine.allows(
                WorkOrderStatus.PENDING_VERIFICATION, WorkOrderStatus.IN_PROGRESS));
        assertTrue(WorkOrderStateMachine.allows(
                WorkOrderStatus.PENDING_VERIFICATION, WorkOrderStatus.COMPLETED));
        assertTrue(WorkOrderStateMachine.allows(WorkOrderStatus.ASSIGNED, WorkOrderStatus.OPEN));
        assertFalse(WorkOrderStateMachine.allows(WorkOrderStatus.OPEN, WorkOrderStatus.COMPLETED));
        assertFalse(WorkOrderStateMachine.allows(WorkOrderStatus.COMPLETED, WorkOrderStatus.IN_PROGRESS));
        assertFalse(WorkOrderStateMachine.allows(WorkOrderStatus.CANCELLED, WorkOrderStatus.ASSIGNED));
    }
}
