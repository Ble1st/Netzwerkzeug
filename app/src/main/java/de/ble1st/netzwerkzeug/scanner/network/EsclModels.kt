package de.ble1st.netzwerkzeug.scanner.network

import java.net.InetAddress

/** A network scanner found via mDNS discovery or entered manually by IP. */
data class DiscoveredScanner(
    val name: String,
    val host: InetAddress,
    val port: Int,
    val useTls: Boolean = false,
) {
    val baseUrl: String get() = "${if (useTls) "https" else "http"}://${host.hostAddress}:$port"
}

enum class ScanSource { FLATBED, FEEDER }

enum class ScanColorMode { COLOR, GRAYSCALE, BLACK_AND_WHITE }

/**
 * Capabilities of one input source (platen or feeder), as advertised in that source's
 * `*InputCaps` section of ScannerCapabilities. Kept per-source on purpose: platen and ADF
 * frequently advertise *different* resolution and format sets, and asking the ADF for a
 * platen-only resolution is one of the settings combinations real firmware handles badly.
 *
 * [maxWidthThreeHundredths]/[maxHeightThreeHundredths] are in the same 1/300-inch units the
 * device itself uses (`escl:ThreeHundredthsOfInches`) — they feed straight into the
 * `pwg:ScanRegions` block of a scan request without any unit conversion.
 * [advertisesFormatExt] records whether this source's caps used `scan:DocumentFormatExt`
 * (an eSCL ≥2.6 element) — the request mirrors whichever form the device itself speaks.
 */
data class SourceCapabilities(
    val colorModes: Set<ScanColorMode> = emptySet(),
    val resolutionsDpi: Set<Int> = emptySet(),
    val documentFormats: Set<String> = emptySet(),
    val maxWidthThreeHundredths: Int? = null,
    val maxHeightThreeHundredths: Int? = null,
    val advertisesFormatExt: Boolean = false,
)

data class ScannerCapabilities(
    val platen: SourceCapabilities? = null,
    val feeder: SourceCapabilities? = null,
    val supportsDuplexFeeder: Boolean = false,
) {
    val supportsFlatbed: Boolean get() = platen != null
    val supportsFeeder: Boolean get() = feeder != null

    fun forSource(source: ScanSource): SourceCapabilities? =
        if (source == ScanSource.FEEDER) feeder else platen

    /** Union across sources — for UI chips that are not source-specific. */
    val supportedColorModes: Set<ScanColorMode>
        get() = ((platen?.colorModes ?: emptySet()) + (feeder?.colorModes ?: emptySet()))
            .ifEmpty { setOf(ScanColorMode.COLOR) }
}

/** `pwg:State` of the whole device, from the ScannerStatus endpoint. */
enum class ScannerState { IDLE, PROCESSING, TESTING, STOPPED, DOWN, UNKNOWN }

/**
 * `scan:AdfState`. [ScannerAdfState.LOADED] is the only value from which starting a feeder job is
 * safe — every other value means the ADF either has nothing to pull or is already in a fault
 * condition, and starting a job anyway is what makes the pick roller retry-cycle against an empty
 * or misaligned tray.
 */
enum class ScannerAdfState { LOADED, EMPTY, PROCESSING, JAM, MISPICK, HATCH_OPEN, FAULT, UNKNOWN }

data class ScannerStatus(
    val state: ScannerState,
    val adfState: ScannerAdfState,
)

/** Progress callback payload: one event per page as it arrives during a scan job. */
data class ScannedPageResult(val pageIndex: Int, val bitmap: android.graphics.Bitmap)

/**
 * Typed failure modes for the eSCL client. Deliberately never lets a raw exception surface to the
 * UI — every failure path (network, protocol, device-state) is named here so the UI can show a
 * meaningful message and so the caller never has to guess whether a retry is safe.
 */
sealed class EsclError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    class DiscoveryTimeout : EsclError("Kein Netzwerk-Scanner gefunden.")
    class ConnectionFailed(cause: Throwable? = null) : EsclError("Verbindung zum Scanner fehlgeschlagen.", cause)
    class InvalidResponse(detail: String) : EsclError("Unerwartete Antwort vom Scanner: $detail")
    class JobRejected(detail: String) : EsclError("Der Scanner hat den Auftrag abgelehnt: $detail")
    class DeviceBusy : EsclError("Der Scanner ist gerade beschäftigt.")
    class TransferIncomplete(detail: String) : EsclError("Übertragung der Seite unvollständig: $detail")
    class Cancelled : EsclError("Scan wurde abgebrochen.")

    /** Pre-flight refused the job because the device is not in a state that can accept one. */
    class DeviceNotReady(detail: String) : EsclError("Der Scanner ist nicht bereit: $detail")

    /** Pre-flight refused a feeder job — starting one anyway risks jamming the ADF. */
    class FeederNotReady(detail: String) : EsclError("Der Einzug ist nicht bereit: $detail")

    /** No usable image format in common between app and device. */
    class UnsupportedFormat(detail: String) : EsclError("Kein unterstütztes Bildformat: $detail")
}
