package com.deviceinfo.auto

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LatestRequestGateTest {

    @Test
    fun newerRequestSupersedesOlderRequestInSameDomain() {
        val gate = LatestRequestGate()
        val old = gate.next("location")
        val latest = gate.next("location")

        assertFalse(gate.isCurrent("location", old))
        assertTrue(gate.isCurrent("location", latest))
    }

    @Test
    fun requestsInDifferentDomainsRemainCurrent() {
        val gate = LatestRequestGate()
        val location = gate.next("location")
        val battery = gate.next("battery")

        assertTrue(gate.isCurrent("location", location))
        assertTrue(gate.isCurrent("battery", battery))
    }
}
