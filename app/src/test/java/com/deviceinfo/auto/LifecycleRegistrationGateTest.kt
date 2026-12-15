package com.deviceinfo.auto

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LifecycleRegistrationGateTest {

    @Test
    fun asyncRegistration_successAfterDeactivate_removesBeforeFutureRequest() {
        val gate = AsyncRegistrationGate()

        assertEquals(AsyncRegistrationGate.Operation.REQUEST, gate.activate())
        assertEquals(AsyncRegistrationGate.Operation.NONE, gate.deactivate())
        assertEquals(AsyncRegistrationGate.Operation.REMOVE, gate.requestSucceeded())
        assertEquals(AsyncRegistrationGate.State.REMOVING, gate.state)

        assertEquals(AsyncRegistrationGate.Operation.NONE, gate.activate())
        assertEquals(AsyncRegistrationGate.Operation.REQUEST, gate.removalFinished())
        assertEquals(AsyncRegistrationGate.State.REQUESTING, gate.state)
    }

    @Test
    fun asyncRegistration_activeDeactivate_isIdempotentUntilRemovalFinishes() {
        val gate = AsyncRegistrationGate()

        gate.activate()
        assertEquals(AsyncRegistrationGate.Operation.NONE, gate.requestSucceeded())
        assertEquals(AsyncRegistrationGate.Operation.REMOVE, gate.deactivate())
        assertEquals(AsyncRegistrationGate.Operation.NONE, gate.deactivate())
        assertEquals(AsyncRegistrationGate.Operation.NONE, gate.removalFinished())
        assertEquals(AsyncRegistrationGate.State.IDLE, gate.state)
    }

    @Test
    fun activeGeneration_stopInvalidatesDelayedPermissionCallback() {
        val gate = ActiveGenerationGate()
        val first = gate.start()

        assertTrue(gate.isCurrent(first))
        gate.stop()

        assertFalse(gate.isCurrent(first))
        assertFalse(gate.isActive())
        val second = gate.start()
        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }

    @Test
    fun asyncRegistration_failedRequest_canBeRetriedAfterNewActivation() {
        val gate = AsyncRegistrationGate()

        assertEquals(AsyncRegistrationGate.Operation.REQUEST, gate.activate())
        assertEquals(AsyncRegistrationGate.Operation.NONE, gate.requestFailed())
        assertEquals(AsyncRegistrationGate.State.IDLE, gate.state)
        assertEquals(AsyncRegistrationGate.Operation.REQUEST, gate.activate())
    }

    @Test
    fun activeGeneration_newStartInvalidatesEarlierGenerationWithoutStop() {
        val gate = ActiveGenerationGate()
        val first = gate.start()
        val second = gate.start()

        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
    }
}
