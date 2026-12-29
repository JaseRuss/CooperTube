package com.jaseruss.coopertube.data.security

import com.jaseruss.coopertube.InMemoryPreferences
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.util.PinHasher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinGateTest {
    private var time = 1_000L
    private val settings = SettingsDataStore(InMemoryPreferences())
    private val gate = PinGate(settings, now = { time })

    @Test
    fun `only the right PIN unlocks`() = runTest {
        gate.setPin("4821")
        assertFalse(gate.isUnlocked)
        assertEquals(PinResult.Wrong, gate.tryUnlock("1234"))
        assertFalse(gate.isUnlocked)
        assertEquals(PinResult.Correct, gate.tryUnlock("4821"))
        assertTrue(gate.isUnlocked)
        gate.lock()
        assertFalse(gate.isUnlocked)
    }

    @Test
    fun `nothing unlocks before a PIN is set`() = runTest {
        assertEquals(PinResult.Wrong, gate.tryUnlock("0000"))
        assertFalse(gate.isUnlocked)
    }

    @Test
    fun `five wrong tries mean a wait, even for the right PIN`() = runTest {
        gate.setPin("4821")
        repeat(4) { assertEquals(PinResult.Wrong, gate.tryUnlock("0000")) }
        assertEquals(PinResult.Locked(30), gate.tryUnlock("0000"))
        time += 10_000
        assertEquals(PinResult.Locked(20), gate.tryUnlock("4821"))
        time += 20_000
        assertEquals(PinResult.Correct, gate.tryUnlock("4821"))
    }

    @Test
    fun `a short trip to another app keeps it open and a long one locks it`() = runTest {
        gate.setPin("4821")
        gate.tryUnlock("4821")
        gate.onAppLeft()
        time += 60_000
        gate.onAppReturned()
        assertTrue(gate.isUnlocked)
        gate.onAppLeft()
        time += 60_001
        gate.onAppReturned()
        assertFalse(gate.isUnlocked)
    }

    @Test
    fun `the PIN itself is never stored`() = runTest {
        gate.setPin("4821")
        val first = settings.settings.first()
        assertFalse(first.pinHash!!.contains("4821"))
        gate.setPin("4821")
        assertNotEquals(first.pinHash, settings.settings.first().pinHash)
    }

    @Test
    fun `a PIN has four to six digits`() {
        listOf("1234", "12345", "123456").forEach { assertTrue(it, PinHasher.isValidPin(it)) }
        listOf("", "123", "1234567", "12a4", "١٢٣٤").forEach { assertFalse(it, PinHasher.isValidPin(it)) }
    }
}
