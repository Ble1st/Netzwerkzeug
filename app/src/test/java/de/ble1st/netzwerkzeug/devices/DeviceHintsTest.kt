package de.ble1st.netzwerkzeug.devices

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceHintsTest {
    @Test fun gatewayWins() {
        assertEquals("Router / Gateway", DeviceHints.guess(setOf(9100), isGateway = true, hostname = null))
    }

    @Test fun typicalDevices() {
        assertEquals("Drucker / Multifunktionsgerät", DeviceHints.guess(setOf(80, 631, 9100), false, null))
        assertEquals("NAS (Synology?)", DeviceHints.guess(setOf(5000, 5001, 445), false, null))
        assertEquals("Windows-PC/-Server", DeviceHints.guess(setOf(135, 139, 445), false, null))
        assertEquals("NAS / Linux-Server mit Samba", DeviceHints.guess(setOf(22, 139, 445), false, null))
        assertEquals("Android-Gerät", DeviceHints.guess(emptySet(), false, "Galaxy-A15.fritz.box"))
        assertEquals("Unbekannt (keine offenen Ports – z. B. Smartphone)", DeviceHints.guess(emptySet(), false, null))
    }
}
