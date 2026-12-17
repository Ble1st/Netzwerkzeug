package de.ble1st.netzwerkzeug.scanner.network

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import de.ble1st.netzwerkzeug.log.TLog

private const val LOG_TAG = "EsclClient"

/**
 * eSCL (AirScan) client.
 *
 * ## Physical-safety rules
 *
 * A scan job drives a motor. Every rule below exists because breaking it can damage or wedge real
 * hardware, and they are not negotiable for the sake of a faster failure path:
 *
 * 1. **Never abort a transfer that is merely slow.** [SCAN_READ_TIMEOUT_MS] is generous by design.
 *    A 300 dpi colour A4 page can take a minute between job creation and the first response byte
 *    (lamp warm-up, carriage homing, full traverse). Timing that out and tearing down the socket
 *    while the mechanism is moving is what faults a flatbed and jams an ADF.
 * 2. **Never cancel while the mechanism is moving if it can be avoided.** `DELETE` on a job is a
 *    hard cancel. On the feeder that stops a sheet mid-path. [releaseJob] therefore waits — bounded
 *    — for the device to leave `Processing` before it deletes.
 * 3. **Never start a job the device has not said it can take.** [preflight] reads ScannerStatus and
 *    refuses unless the device is `Idle`, and for feeder jobs unless the ADF reports `Loaded`.
 *    Starting a feeder job against an empty or misaligned tray makes the pick roller retry-cycle.
 * 4. **Never send a settings document the device did not advertise.** Resolution and image format
 *    are chosen from that specific input source's capabilities, never hardcoded.
 * 5. **Never retry a job-creating POST**, and only ever poll the idempotent status endpoint — a
 *    retried POST can spawn a second concurrent job on the device.
 *
 * The single-job [jobMutex] and the `finally`-guaranteed release back all of this up rather than
 * any one of them being trusted alone.
 */
class EsclClient {

    private val jobMutex = Mutex()

    // Absicht: ein Fehler aus Netzwerk-Stack oder Geraet darf das Werkzeug nie abbrechen.
    @Suppress("TooGenericExceptionCaught")
    suspend fun fetchCapabilities(scanner: DiscoveredScanner): Result<ScannerCapabilities> = withContext(Dispatchers.IO) {
        try {
            val connection = openConnection("${scanner.baseUrl}/eSCL/ScannerCapabilities", "GET")
            val capabilities = try {
                val code = connection.responseCode
                if (code != HttpURLConnection.HTTP_OK) {
                    TLog.w(LOG_TAG, "ScannerCapabilities HTTP $code von ${scanner.baseUrl}")
                    throw EsclError.ConnectionFailed()
                }
                connection.inputStream.use { EsclXml.parseCapabilities(it) }
            } finally {
                connection.disconnect()
            }
            Result.success(capabilities)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TLog.w(LOG_TAG, "fetchCapabilities fehlgeschlagen für ${scanner.baseUrl}", e)
            Result.failure(toEsclError(e))
        }
    }

    /** Current device/ADF state, for pre-flight checks and for the UI to show before a scan. */
    suspend fun fetchStatus(scanner: DiscoveredScanner): Result<ScannerStatus> = withContext(Dispatchers.IO) {
        try {
            Result.success(readStatus(scanner))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            TLog.w(LOG_TAG, "ScannerStatus fehlgeschlagen für ${scanner.baseUrl}", e)
            Result.failure(toEsclError(e))
        }
    }

    /**
     * Runs one full scan job end-to-end: pre-flight, create job, wait, download each page.
     * Never more than one job at a time across the whole app ([jobMutex]). [onPage] fires once
     * per page as it arrives so the caller can show live progress and commit pages incrementally.
     *
     * [capabilities] must be the document fetched from *this* scanner; the request is built only
     * from what the chosen [source] actually advertises.
     */
    suspend fun scanDocuments(
        scanner: DiscoveredScanner,
        capabilities: ScannerCapabilities,
        source: ScanSource,
        colorMode: ScanColorMode,
        onPage: suspend (Bitmap) -> Unit,
    ): Result<Int> = jobMutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                val settings = resolveSettings(capabilities, source, colorMode)
                preflight(scanner, source)
                // withTimeoutOrNull wraps runJob directly (not via runCatching) so its own
                // internal timeout-cancellation detection works correctly — swallowing that
                // exception one layer down would make it return the block's value instead of
                // null, silently breaking the timeout branch below.
                val pageCount = withTimeoutOrNull(jobTimeoutMs(source)) {
                    runJob(scanner, source, settings, onPage)
                }
                if (pageCount != null) {
                    Result.success(pageCount)
                } else {
                    TLog.w(LOG_TAG, "eSCL-Job-Timeout erreicht für ${scanner.baseUrl}")
                    Result.failure(EsclError.TransferIncomplete("Zeitüberschreitung des gesamten Auftrags"))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TLog.w(LOG_TAG, "eSCL-Scan fehlgeschlagen", e)
                Result.failure(toEsclError(e))
            }
        }
    }

    /** Resolution, image format and scan region actually supported by the selected input source. */
    private data class JobSettings(
        val source: ScanSource,
        val colorMode: ScanColorMode,
        val resolutionDpi: Int,
        val documentFormat: String,
        val regionWidth: Int,
        val regionHeight: Int,
        val sendFormatExt: Boolean,
    )

    private fun resolveSettings(
        capabilities: ScannerCapabilities,
        source: ScanSource,
        colorMode: ScanColorMode,
    ): JobSettings {
        val caps = capabilities.forSource(source)
            ?: throw EsclError.DeviceNotReady(
                if (source == ScanSource.FEEDER) "kein Einzug vorhanden" else "kein Flachbett vorhanden",
            )

        // Prefer the target dpi; otherwise the closest advertised value below it, else the
        // smallest one offered. Asking for a resolution the source never listed is undefined.
        val resolution = when {
            caps.resolutionsDpi.isEmpty() -> PREFERRED_RESOLUTION_DPI
            PREFERRED_RESOLUTION_DPI in caps.resolutionsDpi -> PREFERRED_RESOLUTION_DPI
            else -> caps.resolutionsDpi.filter { it <= PREFERRED_RESOLUTION_DPI }.maxOrNull()
                ?: caps.resolutionsDpi.min()
        }

        // Only formats BitmapFactory can decode. If the source advertises formats and none of
        // them are decodable, fail loudly here rather than moving the scan head for a payload we
        // would have to throw away.
        val format = when {
            caps.documentFormats.isEmpty() -> EsclXml.DECODABLE_FORMATS.first()
            else -> EsclXml.DECODABLE_FORMATS.firstOrNull { it in caps.documentFormats }
                ?: throw EsclError.UnsupportedFormat(caps.documentFormats.joinToString())
        }

        // Scan region = the full area this source itself advertised (1/300-inch units, no
        // conversion). The fallback is deliberately Letter-sized (2550×3300 = 8.5"×11") — the
        // most common physical platen class — rather than anything larger: a region beyond the
        // mechanism's physical range is exactly the failure this block exists to prevent.
        val width = caps.maxWidthThreeHundredths ?: FALLBACK_REGION_WIDTH
        val height = caps.maxHeightThreeHundredths ?: FALLBACK_REGION_HEIGHT

        TLog.i(LOG_TAG, "eSCL-Auftrag: $source, $colorMode, $resolution dpi, $format, Region ${width}x$height/300in")
        return JobSettings(
            source = source,
            colorMode = colorMode,
            resolutionDpi = resolution,
            documentFormat = format,
            regionWidth = width,
            regionHeight = height,
            sendFormatExt = caps.advertisesFormatExt,
        )
    }

    /**
     * Refuses to create a job unless the device says it can take one. Rule 3 in the class KDoc:
     * this is the check that keeps a feeder job off an empty or already-jammed ADF.
     *
     * A device that answers nothing usable (`UNKNOWN`) is allowed through — some firmware omits
     * `pwg:State` entirely — but a device that explicitly reports a bad state never is.
     */
    private fun preflight(scanner: DiscoveredScanner, source: ScanSource) {
        val status = try {
            readStatus(scanner)
        } catch (e: EsclError.InvalidResponse) {
            TLog.w(LOG_TAG, "ScannerStatus nicht auswertbar — Pre-Flight übersprungen", e)
            return
        }
        TLog.i(LOG_TAG, "Pre-Flight: Gerät=${status.state}, Einzug=${status.adfState}")

        when (status.state) {
            ScannerState.PROCESSING, ScannerState.TESTING -> throw EsclError.DeviceBusy()
            ScannerState.STOPPED -> throw EsclError.DeviceNotReady("Gerät gestoppt (Papierstau, Klappe offen o. Ä.)")
            ScannerState.DOWN -> throw EsclError.DeviceNotReady("Gerät nicht betriebsbereit")
            ScannerState.IDLE, ScannerState.UNKNOWN -> Unit
        }

        if (source != ScanSource.FEEDER) return
        when (status.adfState) {
            ScannerAdfState.LOADED -> Unit
            // An ADF that reports nothing is common on flatbed-only-ish firmware; the job will
            // simply return no pages, which is recoverable. Every named fault state is not.
            ScannerAdfState.UNKNOWN -> TLog.w(LOG_TAG, "Einzugsstatus unbekannt — Auftrag wird trotzdem gestartet")
            ScannerAdfState.EMPTY -> throw EsclError.FeederNotReady("kein Papier eingelegt")
            ScannerAdfState.PROCESSING -> throw EsclError.FeederNotReady("Einzug arbeitet noch")
            ScannerAdfState.JAM -> throw EsclError.FeederNotReady("Papierstau — bitte Papier entfernen")
            ScannerAdfState.MISPICK -> throw EsclError.FeederNotReady("Papier wurde nicht eingezogen — bitte neu einlegen")
            ScannerAdfState.HATCH_OPEN -> throw EsclError.FeederNotReady("Klappe offen")
            ScannerAdfState.FAULT -> throw EsclError.FeederNotReady("Störung am Einzug")
        }
    }

    private fun readStatus(scanner: DiscoveredScanner): ScannerStatus {
        val connection = openConnection("${scanner.baseUrl}/eSCL/ScannerStatus", "GET")
        return try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw EsclError.InvalidResponse("ScannerStatus HTTP ${connection.responseCode}")
            }
            connection.inputStream.use { EsclXml.parseScannerStatus(it) }
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun runJob(
        scanner: DiscoveredScanner,
        source: ScanSource,
        settings: JobSettings,
        onPage: suspend (Bitmap) -> Unit,
    ): Int {
        val jobUrl = createJob(scanner, settings)
        TLog.i(LOG_TAG, "eSCL-Job erstellt: $jobUrl")
        try {
            waitUntilReady(scanner)
            var pageCount = 0
            while (true) {
                val page = fetchNextDocument(jobUrl, pageCount) ?: break
                onPage(page)
                pageCount++
            }
            if (pageCount == 0) throw EsclError.TransferIncomplete("keine Seiten empfangen")
            TLog.i(LOG_TAG, "eSCL-Job abgeschlossen: $pageCount Seite(n)")
            return pageCount
        } finally {
            // Guaranteed cleanup: runs even if this coroutine was cancelled by withTimeoutOrNull
            // above or by the caller (user cancel) — NonCancellable is required for that, a plain
            // suspend call here would otherwise throw immediately instead of executing.
            withContext(NonCancellable) { releaseJob(scanner, jobUrl, source) }
        }
    }

    private fun createJob(scanner: DiscoveredScanner, settings: JobSettings): String {
        val body = EsclXml.buildScanSettingsXml(
            source = settings.source,
            colorMode = settings.colorMode,
            resolutionDpi = settings.resolutionDpi,
            documentFormat = settings.documentFormat,
            regionWidth = settings.regionWidth,
            regionHeight = settings.regionHeight,
            sendFormatExt = settings.sendFormatExt,
        ).toByteArray(Charsets.UTF_8)
        val connection = openConnection("${scanner.baseUrl}/eSCL/ScanJobs", "POST")
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "text/xml")
        connection.setRequestProperty("Content-Length", body.size.toString())
        try {
            connection.outputStream.use { it.write(body) }
            val code = connection.responseCode
            val location = connection.getHeaderField("Location")
            when (code) {
                HttpURLConnection.HTTP_CREATED -> Unit
                HttpURLConnection.HTTP_UNAVAILABLE -> throw EsclError.DeviceBusy()
                HttpURLConnection.HTTP_CONFLICT -> throw EsclError.DeviceBusy()
                else -> throw EsclError.JobRejected("HTTP $code")
            }
            if (location.isNullOrBlank()) throw EsclError.InvalidResponse("keine Job-URL in der Antwort")
            return resolveJobUrl(scanner, location)
        } finally {
            connection.disconnect()
        }
    }

    private fun resolveJobUrl(scanner: DiscoveredScanner, location: String): String =
        if (location.startsWith("http://") || location.startsWith("https://")) {
            location
        } else {
            "${scanner.baseUrl}/${location.trimStart('/')}"
        }

    /**
     * Gives the device a short head start before the first `NextDocument`, by polling the
     * *ScannerStatus* endpoint. The job resource itself is never GET-ed: eSCL defines exactly
     * `GET .../NextDocument` and `DELETE` on it and nothing else, and an undefined GET against a
     * live job is handled unpredictably from vendor to vendor.
     *
     * This is only a courtesy delay — `NextDocument` blocks server-side until the page is ready
     * anyway, so a device that never reports `Processing` costs nothing here.
     */
    private suspend fun waitUntilReady(scanner: DiscoveredScanner) {
        repeat(MAX_STATUS_POLLS) { attempt ->
            val state = runCatching { readStatus(scanner).state }.getOrNull()
            if (state != ScannerState.PROCESSING) return
            delay(pollBackoffMs(attempt))
        }
    }

    /**
     * Null once the device signals "no more pages".
     *
     * The read timeout here is [SCAN_READ_TIMEOUT_MS], not the short control timeout: this request
     * blocks until the mechanism has physically scanned the page, and cutting it short is rule 1
     * in the class KDoc. A short-read is reported but does not fail the job — a mismatched
     * `Content-Length` (chunked encoding, gzip, firmware that reports the pre-compression size) is
     * not worth cancelling a job over once the bytes decode.
     */
    private suspend fun fetchNextDocument(jobUrl: String, pageIndex: Int): Bitmap? {
        repeat(MAX_DOCUMENT_RETRIES) { attempt ->
            val connection = openConnection("$jobUrl/NextDocument", "GET", SCAN_READ_TIMEOUT_MS)
            try {
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        val expectedLength = connection.contentLength
                        val bytes = connection.inputStream.use { it.readBytes() }
                        if (expectedLength > 0 && bytes.size != expectedLength) {
                            TLog.w(LOG_TAG, "Seite $pageIndex: Content-Length $expectedLength, gelesen ${bytes.size}")
                        }
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            ?: throw EsclError.TransferIncomplete("Seite $pageIndex: Bild konnte nicht dekodiert werden")
                        TLog.d(LOG_TAG, "eSCL-Seite $pageIndex empfangen (${bytes.size} Bytes)")
                        return bitmap
                    }
                    HttpURLConnection.HTTP_NOT_FOUND, HttpURLConnection.HTTP_GONE -> return null
                    HttpURLConnection.HTTP_UNAVAILABLE -> {
                        TLog.d(LOG_TAG, "Seite $pageIndex noch nicht bereit (Versuch ${attempt + 1})")
                    }
                    else -> throw EsclError.TransferIncomplete("Seite $pageIndex: HTTP $code")
                }
            } finally {
                connection.disconnect()
            }
            delay(pollBackoffMs(attempt))
        }
        throw EsclError.TransferIncomplete("Seite $pageIndex: Zeitüberschreitung beim Warten auf die Seite")
    }

    /**
     * Releases the device-side job — but waits for the mechanism to come to rest first.
     *
     * `DELETE` is a hard cancel. Issuing it while the device is still `Processing` stops a feeder
     * sheet mid-path, which is exactly how the scan module gets wedged. So on any abnormal exit
     * (timeout, user cancel, transfer error) this polls ScannerStatus until the device leaves
     * `Processing` — bounded by [releaseWaitMs], longer for the feeder since a sheet in transit
     * needs to finish its path — and only then deletes. On the normal success path the device is
     * already idle and the first poll returns immediately.
     */
    private suspend fun releaseJob(scanner: DiscoveredScanner, jobUrl: String, source: ScanSource) {
        awaitMechanismIdle(scanner, source)
        runCatching {
            withContext(Dispatchers.IO) {
                val connection = openConnection(jobUrl, "DELETE")
                try {
                    TLog.i(LOG_TAG, "eSCL-Job freigegeben: $jobUrl (HTTP ${connection.responseCode})")
                } finally {
                    connection.disconnect()
                }
            }
        }.onFailure { TLog.w(LOG_TAG, "Job-Freigabe fehlgeschlagen für $jobUrl — Gerät ggf. weiter belegt", it) }
    }

    private suspend fun awaitMechanismIdle(scanner: DiscoveredScanner, source: ScanSource) {
        val deadline = System.currentTimeMillis() + releaseWaitMs(source)
        while (System.currentTimeMillis() < deadline) {
            val state = withContext(Dispatchers.IO) { runCatching { readStatus(scanner).state }.getOrNull() }
            if (state != ScannerState.PROCESSING) return
            TLog.d(LOG_TAG, "Warte auf Stillstand der Mechanik vor Job-Freigabe")
            delay(RELEASE_POLL_INTERVAL_MS)
        }
        TLog.w(LOG_TAG, "Mechanik meldet nach Wartezeit weiterhin 'Processing' — Job wird trotzdem freigegeben")
    }

    /**
     * Converts a raw network/TLS exception into a typed [EsclError] so the UI never has to show
     * an "unknown error" for a perfectly identifiable cause.
     */
    private fun toEsclError(t: Throwable): Throwable = when {
        t is EsclError -> t
        t is IOException -> EsclError.ConnectionFailed(t)
        else -> t
    }

    /**
     * eSCL devices on `_uscans._tcp` almost always present a self-signed certificate — there is no
     * CA to validate them against, and Android's default trust store will always reject them. This
     * client's job is to talk to a specific, user-selected LAN device the user just picked from a
     * discovery list (or entered by IP), not to browse the open internet, so skipping certificate
     * chain/hostname validation here is a deliberate, narrowly-scoped trust decision — it only
     * affects [HttpsURLConnection]s this class itself opens, never any other HTTPS traffic
     * elsewhere in the app (e.g. `:fisi`'s `HttpChecker`, which still validates normally).
     */
    private val permissiveSslContext: SSLContext by lazy {
        // Bewusst: eSCL-Drucker im LAN haben selbstsignierte Zertifikate (siehe KDoc oben).
        @SuppressLint("CustomX509TrustManager", "TrustAllX509TrustManager")
        val trustAll = object : X509TrustManager {
            // Bewusst: selbstsignierte eSCL-Drucker im LAN; das Vertrauen ist auf diesen einen
            // Kontext beschraenkt, der Rest der App prueft normal (siehe KDoc oben).
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit // NOSONAR
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit // NOSONAR
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        }
        // Bewusst: eSCL-Drucker im LAN koennen nur alte TLS-Versionen aushandeln (siehe KDoc oben);
        // das Vertrauen ist auf diesen Kontext beschraenkt.
        // nosemgrep: kotlin_crypto_rule-WeakTLSProtocolVersion
        SSLContext.getInstance("TLS").apply { init(null, arrayOf(trustAll), SecureRandom()) } // NOSONAR
    }

    private fun openConnection(
        url: String,
        method: String,
        readTimeoutMs: Int = CONTROL_READ_TIMEOUT_MS,
    ): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection // nosemgrep
        connection.requestMethod = method
        connection.connectTimeout = CONNECT_TIMEOUT_MS
        connection.readTimeout = readTimeoutMs
        if (connection is HttpsURLConnection) {
            connection.sslSocketFactory = permissiveSslContext.socketFactory
            connection.hostnameVerifier = HostnameVerifier { _, _ -> true }
        }
        return connection
    }

    private fun pollBackoffMs(attempt: Int): Long = (INITIAL_BACKOFF_MS * (attempt + 1)).coerceAtMost(MAX_BACKOFF_MS)

    private fun jobTimeoutMs(source: ScanSource): Long =
        if (source == ScanSource.FEEDER) FEEDER_JOB_TIMEOUT_MS else FLATBED_JOB_TIMEOUT_MS

    private fun releaseWaitMs(source: ScanSource): Long =
        if (source == ScanSource.FEEDER) FEEDER_RELEASE_WAIT_MS else FLATBED_RELEASE_WAIT_MS

    private companion object {
        const val CONNECT_TIMEOUT_MS = 8_000

        /** Short timeout, for control requests that a healthy device answers immediately. */
        const val CONTROL_READ_TIMEOUT_MS = 10_000

        /**
         * Long timeout, for `NextDocument` only. Must comfortably exceed the worst-case time a
         * device needs to warm up, home the carriage and traverse a full page at the requested
         * resolution — see rule 1 in the class KDoc.
         */
        const val SCAN_READ_TIMEOUT_MS = 180_000

        const val PREFERRED_RESOLUTION_DPI = 300

        /** US Letter at 1/300-inch units — see resolveSettings for why not larger. */
        const val FALLBACK_REGION_WIDTH = 2550
        const val FALLBACK_REGION_HEIGHT = 3300
        const val MAX_STATUS_POLLS = 6
        const val MAX_DOCUMENT_RETRIES = 15
        const val INITIAL_BACKOFF_MS = 500L
        const val MAX_BACKOFF_MS = 4_000L
        const val FLATBED_JOB_TIMEOUT_MS = 5 * 60_000L
        const val FEEDER_JOB_TIMEOUT_MS = 15 * 60_000L
        const val RELEASE_POLL_INTERVAL_MS = 1_000L
        const val FLATBED_RELEASE_WAIT_MS = 30_000L

        /** A sheet already in the transport must be allowed to finish its path before a cancel. */
        const val FEEDER_RELEASE_WAIT_MS = 60_000L
    }
}
