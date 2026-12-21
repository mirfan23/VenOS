package com.vendsar.venos.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class InterruptedReconnectTest {
    private fun decide(
        pending: Boolean = true,
        registered: Boolean = false,
        consent: Boolean = true,
        bankingPaused: Boolean = false,
        canWriteSettings: Boolean = true,
    ) = interruptedReconnect(pending, registered, consent, bankingPaused, canWriteSettings)

    @Test
    fun addsVenOSBackWhenItsOwnReconnectWasCutShort() {
        assertEquals(InterruptedReconnect.AddBack, decide())
    }

    @Test
    fun doesNothingWithoutAnInterruptedReconnect() {
        // A missing service without the marker was turned off by the user and stays off.
        assertEquals(InterruptedReconnect.None, decide(pending = false))
    }

    @Test
    fun forgetsTheReconnectWhenNothingShouldBeAdded() {
        assertEquals(InterruptedReconnect.Forget, decide(registered = true))
        assertEquals(InterruptedReconnect.Forget, decide(consent = false))
        assertEquals("Banking adds VenOS back itself", InterruptedReconnect.Forget, decide(bankingPaused = true))
    }

    @Test
    fun waitsForPermissionBeforeChangingTheList() {
        assertEquals(InterruptedReconnect.Wait, decide(canWriteSettings = false))
    }
}
