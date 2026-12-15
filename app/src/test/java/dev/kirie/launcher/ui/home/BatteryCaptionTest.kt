package dev.kirie.launcher.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryCaptionTest {
    @Test
    fun captions() {
        assertEquals("Battery", batteryCaption(charging = false, full = false, chargeLeftMillis = -1))
        assertEquals("Charging", batteryCaption(charging = true, full = false, chargeLeftMillis = -1))
        assertEquals("Full in 42m", batteryCaption(charging = true, full = false, chargeLeftMillis = 42 * 60_000L))
        assertEquals("Full in 1h 5m", batteryCaption(charging = true, full = false, chargeLeftMillis = 65 * 60_000L))
        assertEquals("Full", batteryCaption(charging = true, full = true, chargeLeftMillis = -1))
    }
}
