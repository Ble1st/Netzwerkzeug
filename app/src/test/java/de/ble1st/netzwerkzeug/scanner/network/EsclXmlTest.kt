package de.ble1st.netzwerkzeug.scanner.network

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Only [EsclXml.buildScanSettingsXml] is covered here — it's pure string templating with no
 * Android dependency. [EsclXml.parseCapabilities]/`parseScannerStatus`/`parseJobState` all go
 * through `android.util.Xml.newPullParser()`, which a plain JVM unit test can't exercise without
 * Robolectric (not a dependency of this project) — out of scope for this pass, see the project's
 * own test-coverage plan.
 */
class EsclXmlTest {

    @Test
    fun `always includes a pwg-ScanRegions block sized to the device's advertised area`() {
        val xml = EsclXml.buildScanSettingsXml(
            source = ScanSource.FLATBED,
            colorMode = ScanColorMode.COLOR,
            resolutionDpi = 300,
            documentFormat = "image/jpeg",
            regionWidth = 2550,
            regionHeight = 3300,
            sendFormatExt = false,
        )

        assertTrue(xml.contains("<pwg:ScanRegions>"))
        assertTrue(xml.contains("<pwg:Width>2550</pwg:Width>"))
        assertTrue(xml.contains("<pwg:Height>3300</pwg:Height>"))
    }

    @Test
    fun `never requests a 1-bit black-and-white image`() {
        val xml = EsclXml.buildScanSettingsXml(
            source = ScanSource.FLATBED,
            colorMode = ScanColorMode.BLACK_AND_WHITE,
            resolutionDpi = 300,
            documentFormat = "image/jpeg",
            regionWidth = 2550,
            regionHeight = 3300,
            sendFormatExt = false,
        )

        assertTrue(xml.contains("<scan:ColorMode>Grayscale8</scan:ColorMode>"))
        assertFalse(xml.contains("BlackAndWhite1"))
    }

    @Test
    fun `only sends DocumentFormatExt when the device advertised it`() {
        val withExt = EsclXml.buildScanSettingsXml(
            ScanSource.FLATBED, ScanColorMode.COLOR, 300, "image/jpeg", 2550, 3300, sendFormatExt = true,
        )
        val withoutExt = EsclXml.buildScanSettingsXml(
            ScanSource.FLATBED, ScanColorMode.COLOR, 300, "image/jpeg", 2550, 3300, sendFormatExt = false,
        )

        assertTrue(withExt.contains("<scan:DocumentFormatExt>image/jpeg</scan:DocumentFormatExt>"))
        assertFalse(withoutExt.contains("DocumentFormatExt"))
    }

    @Test
    fun `only feeder jobs carry a Duplex element`() {
        val feeder = EsclXml.buildScanSettingsXml(
            ScanSource.FEEDER, ScanColorMode.COLOR, 300, "image/jpeg", 2550, 3300, sendFormatExt = false,
        )
        val platen = EsclXml.buildScanSettingsXml(
            ScanSource.FLATBED, ScanColorMode.COLOR, 300, "image/jpeg", 2550, 3300, sendFormatExt = false,
        )

        assertTrue(feeder.contains("<scan:Duplex>false</scan:Duplex>"))
        assertTrue(feeder.contains("<pwg:InputSource>Feeder</pwg:InputSource>"))
        assertFalse(platen.contains("Duplex"))
        assertTrue(platen.contains("<pwg:InputSource>Platen</pwg:InputSource>"))
    }
}
