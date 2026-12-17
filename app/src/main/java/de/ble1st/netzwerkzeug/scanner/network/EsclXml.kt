package de.ble1st.netzwerkzeug.scanner.network

import android.util.Xml
import java.io.InputStream
import org.xmlpull.v1.XmlPullParser

/** Job lifecycle states as reported by a scanner's eSCL job-status endpoint. */
enum class EsclJobState { PENDING, PROCESSING, COMPLETED, CANCELED, ABORTED, UNKNOWN }

/**
 * Minimal, hand-rolled eSCL XML building/parsing. Deliberately namespace-agnostic (compares only
 * the local tag name, ignoring whatever prefix a given vendor's firmware happens to use) since the
 * goal is tolerance of real-world eSCL quirks, not spec-perfect XML processing — an unexpected or
 * malformed response must always resolve to a typed [EsclError], never a crash or a silent wrong
 * guess.
 */
object EsclXml {

    /** Image formats this client can actually decode into a Bitmap, in order of preference. */
    val DECODABLE_FORMATS = listOf("image/jpeg", "image/png")

    /**
     * Builds a ScanSettings POST body — element for element and in the same order as
     * sane-airscan's `escl_scan_query()` builds it, because that shape is the one empirically
     * proven against a wide fleet of real firmware (including, verified via its docs, the exact
     * HP Color Laser MFP 178/179 whose firmware crashed on this client's earlier request form).
     * Do not "clean up" the element order: strict-XSD firmware validates the sequence.
     *
     * Deliberate points, all device-safety-relevant:
     *
     * - **`pwg:ScanRegions` is always sent**, with offsets 0/0 and the *device's own advertised*
     *   max width/height in `escl:ThreeHundredthsOfInches`. An earlier version omitted the block
     *   entirely, assuming a full-area default — real firmware (see above) crashed mid-scan on
     *   that request, consistent with the mechanism running without a defined end point. Every
     *   battle-tested client always sends the region.
     * - **No 1-bit request.** `BlackAndWhite1` cannot be carried by JPEG; black-and-white is
     *   requested as `Grayscale8` and thresholded locally.
     * - **`scan:DocumentFormatExt` only when the device itself advertised the Ext form**
     *   ([sendFormatExt]); `pwg:DocumentFormat` is always sent. Mirrors sane-airscan's
     *   `DEVCAPS_SOURCE_SCAN_DOCFMT_EXT` behaviour.
     * - **`scan:Duplex` accompanies feeder jobs** (always `false` — this client scans simplex),
     *   matching sane-airscan's "non-platen only" rule.
     *
     * [resolutionDpi], [documentFormat] and the region size must already have been resolved
     * against the *target source's* advertised capabilities by the caller.
     */
    fun buildScanSettingsXml(
        source: ScanSource,
        colorMode: ScanColorMode,
        resolutionDpi: Int,
        documentFormat: String,
        regionWidth: Int,
        regionHeight: Int,
        sendFormatExt: Boolean,
    ): String {
        val inputSource = if (source == ScanSource.FEEDER) "Feeder" else "Platen"
        val colorModeValue = when (colorMode) {
            ScanColorMode.COLOR -> "RGB24"
            ScanColorMode.GRAYSCALE, ScanColorMode.BLACK_AND_WHITE -> "Grayscale8"
        }
        val formatExtLine = if (sendFormatExt) {
            "\n            |  <scan:DocumentFormatExt>$documentFormat</scan:DocumentFormatExt>"
        } else {
            ""
        }
        val duplexLine = if (source == ScanSource.FEEDER) {
            "\n            |  <scan:Duplex>false</scan:Duplex>"
        } else {
            ""
        }
        return """
            |<?xml version="1.0" encoding="UTF-8"?>
            |<scan:ScanSettings xmlns:scan="http://schemas.hp.com/imaging/escl/2011/05/03" xmlns:pwg="http://www.pwg.org/schemas/2010/12/sm">
            |  <pwg:Version>2.0</pwg:Version>
            |  <pwg:ScanRegions>
            |    <pwg:ScanRegion>
            |      <pwg:ContentRegionUnits>escl:ThreeHundredthsOfInches</pwg:ContentRegionUnits>
            |      <pwg:XOffset>0</pwg:XOffset>
            |      <pwg:YOffset>0</pwg:YOffset>
            |      <pwg:Width>$regionWidth</pwg:Width>
            |      <pwg:Height>$regionHeight</pwg:Height>
            |    </pwg:ScanRegion>
            |  </pwg:ScanRegions>
            |  <pwg:InputSource>$inputSource</pwg:InputSource>
            |  <scan:ColorMode>$colorModeValue</scan:ColorMode>
            |  <pwg:DocumentFormat>$documentFormat</pwg:DocumentFormat>$formatExtLine
            |  <scan:XResolution>$resolutionDpi</scan:XResolution>
            |  <scan:YResolution>$resolutionDpi</scan:YResolution>$duplexLine
            |</scan:ScanSettings>
        """.trimMargin()
    }

    /**
     * Parses ScannerCapabilities, keeping colour modes / resolutions / formats separated per input
     * source. Sections are tracked by their opening and closing tag rather than by depth, because
     * [XmlPullParser.nextText] consumes the leaf's END_TAG and would otherwise desynchronise any
     * depth bookkeeping.
     *
     * @throws EsclError.InvalidResponse if the capabilities document can't be understood at all.
     */
    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    fun parseCapabilities(input: InputStream): ScannerCapabilities {
        val platen = MutableSourceCaps()
        val feeder = MutableSourceCaps()
        var sawPlaten = false
        var sawFeeder = false
        var supportsDuplex = false
        var current: MutableSourceCaps? = null
        var seenAnyTag = false

        try {
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> {
                        seenAnyTag = true
                        when (parser.localName()) {
                            PLATEN_CAPS -> { sawPlaten = true; current = platen }
                            ADF_SIMPLEX_CAPS -> { sawFeeder = true; current = feeder }
                            ADF_DUPLEX_CAPS -> {
                                sawFeeder = true
                                supportsDuplex = true
                                current = feeder
                            }
                            "ColorMode" -> parser.nextTextSafe().toColorMode()?.let { current?.colorModes += it }
                            // Inside a resolution list these are the discrete steps the source
                            // supports; anywhere else the value is still a resolution the source
                            // named, so collecting both axes' X value is good enough.
                            "XResolution" -> parser.nextTextSafe().toIntOrNull()
                                ?.takeIf { it > 0 }
                                ?.let { current?.resolutions += it }
                            // MaxWidth/MaxHeight are already in 1/300-inch units — exactly what
                            // the request's pwg:ScanRegions block needs, no conversion.
                            "MaxWidth" -> parser.nextTextSafe().toIntOrNull()
                                ?.takeIf { it > 0 }
                                ?.let { current?.maxWidth = it }
                            "MaxHeight" -> parser.nextTextSafe().toIntOrNull()
                                ?.takeIf { it > 0 }
                                ?.let { current?.maxHeight = it }
                            "DocumentFormat" ->
                                parser.nextTextSafe().trim().lowercase()
                                    .takeIf { it.isNotEmpty() }
                                    ?.let { current?.formats += it }
                            "DocumentFormatExt" -> {
                                current?.sawFormatExt = true
                                parser.nextTextSafe().trim().lowercase()
                                    .takeIf { it.isNotEmpty() }
                                    ?.let { current?.formats += it }
                            }
                            else -> Unit
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.localName() in SECTION_TAGS) current = null
                    }
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            throw EsclError.InvalidResponse("ScannerCapabilities: ${e.message ?: e.javaClass.simpleName}")
        }

        if (!seenAnyTag) throw EsclError.InvalidResponse("ScannerCapabilities: leere Antwort")

        return ScannerCapabilities(
            platen = if (sawPlaten) platen.toImmutable() else null,
            feeder = if (sawFeeder) feeder.toImmutable() else null,
            supportsDuplexFeeder = supportsDuplex,
        )
    }

    /**
     * Parses the ScannerStatus document. This is the *only* endpoint eSCL defines for asking how
     * the device is doing — the job resource itself answers no GET other than `/NextDocument`.
     *
     * `pwg:State` also appears nested inside each `scan:JobInfo`, so anything inside a job list is
     * skipped: the device-level state must not be read out of a stale job entry.
     */
    fun parseScannerStatus(input: InputStream): ScannerStatus {
        var state = ScannerState.UNKNOWN
        var adfState = ScannerAdfState.UNKNOWN
        var insideJobs = false

        try {
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                when (event) {
                    XmlPullParser.START_TAG -> when (parser.localName()) {
                        "Jobs", "JobInfo" -> insideJobs = true
                        "State" -> if (!insideJobs && state == ScannerState.UNKNOWN) {
                            state = when (parser.nextTextSafe().trim()) {
                                "Idle" -> ScannerState.IDLE
                                "Processing" -> ScannerState.PROCESSING
                                "Testing" -> ScannerState.TESTING
                                "Stopped" -> ScannerState.STOPPED
                                "Down" -> ScannerState.DOWN
                                else -> ScannerState.UNKNOWN
                            }
                        }
                        "AdfState" -> if (!insideJobs) {
                            adfState = when (parser.nextTextSafe().trim()) {
                                "ScannerAdfLoaded" -> ScannerAdfState.LOADED
                                "ScannerAdfEmpty" -> ScannerAdfState.EMPTY
                                "ScannerAdfProcessing" -> ScannerAdfState.PROCESSING
                                "ScannerAdfJam" -> ScannerAdfState.JAM
                                "ScannerAdfMispick" -> ScannerAdfState.MISPICK
                                "ScannerAdfHatchOpen" -> ScannerAdfState.HATCH_OPEN
                                "" -> ScannerAdfState.UNKNOWN
                                else -> ScannerAdfState.FAULT
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> if (parser.localName() == "Jobs") insideJobs = false
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            throw EsclError.InvalidResponse("ScannerStatus: ${e.message ?: e.javaClass.simpleName}")
        }
        return ScannerStatus(state = state, adfState = adfState)
    }

    /**
     * Parses a job-status response into a known [EsclJobState]. Any text this doesn't recognize
     * maps to [EsclJobState.UNKNOWN] rather than throwing — callers treat UNKNOWN as "keep polling
     * a bounded number of times, then give up", since some vendor firmwares report nonstandard
     * transitional strings that still resolve to Completed/Aborted shortly after.
     */
    fun parseJobState(input: InputStream): EsclJobState {
        try {
            val parser = Xml.newPullParser()
            parser.setInput(input, null)
            var event = parser.eventType
            while (event != XmlPullParser.END_DOCUMENT) {
                if (event == XmlPullParser.START_TAG && parser.localName() == "JobState") {
                    return when (parser.nextTextSafe().trim()) {
                        "Pending" -> EsclJobState.PENDING
                        "Processing" -> EsclJobState.PROCESSING
                        "Completed" -> EsclJobState.COMPLETED
                        "Canceled" -> EsclJobState.CANCELED
                        "Aborted" -> EsclJobState.ABORTED
                        else -> EsclJobState.UNKNOWN
                    }
                }
                event = parser.next()
            }
        } catch (e: Exception) {
            return EsclJobState.UNKNOWN
        }
        return EsclJobState.UNKNOWN
    }

    private const val PLATEN_CAPS = "PlatenInputCaps"
    private const val ADF_SIMPLEX_CAPS = "AdfSimplexInputCaps"
    private const val ADF_DUPLEX_CAPS = "AdfDuplexInputCaps"
    private val SECTION_TAGS = setOf(PLATEN_CAPS, ADF_SIMPLEX_CAPS, ADF_DUPLEX_CAPS)

    private class MutableSourceCaps {
        val colorModes = mutableSetOf<ScanColorMode>()
        val resolutions = mutableSetOf<Int>()
        val formats = mutableSetOf<String>()
        var maxWidth: Int? = null
        var maxHeight: Int? = null
        var sawFormatExt = false

        fun toImmutable() = SourceCapabilities(
            colorModes = colorModes.toSet(),
            resolutionsDpi = resolutions.toSet(),
            documentFormats = formats.toSet(),
            maxWidthThreeHundredths = maxWidth,
            maxHeightThreeHundredths = maxHeight,
            advertisesFormatExt = sawFormatExt,
        )
    }

    private fun String.toColorMode(): ScanColorMode? = when (trim()) {
        "RGB24" -> ScanColorMode.COLOR
        "Grayscale8" -> ScanColorMode.GRAYSCALE
        // A device advertising 1-bit output still gets a Grayscale8 request from us (see
        // buildScanSettingsXml); this only records that the mode is offered at all.
        "BlackAndWhite1" -> ScanColorMode.BLACK_AND_WHITE
        else -> null
    }

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    private fun XmlPullParser.localName(): String = (name ?: "").substringAfter(':')

    private fun XmlPullParser.nextTextSafe(): String = try { nextText() } catch (e: Exception) { "" }
}
