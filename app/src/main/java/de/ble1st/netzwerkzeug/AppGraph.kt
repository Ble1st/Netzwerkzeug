package de.ble1st.netzwerkzeug

import android.annotation.SuppressLint
import android.content.Context
import de.ble1st.netzwerkzeug.audit.AuditEngine
import de.ble1st.netzwerkzeug.audit.AuditRepository
import de.ble1st.netzwerkzeug.audit.checks.DnsAuditCheck
import de.ble1st.netzwerkzeug.audit.checks.HttpAuditCheck
import de.ble1st.netzwerkzeug.audit.checks.PortServiceCheck
import de.ble1st.netzwerkzeug.audit.checks.SshAuditCheck
import de.ble1st.netzwerkzeug.audit.checks.TlsAuditCheck
import de.ble1st.netzwerkzeug.data.AppDatabase
import de.ble1st.netzwerkzeug.devices.PublicIpLookup
import de.ble1st.netzwerkzeug.scanner.data.ScanRepository
import de.ble1st.netzwerkzeug.scanner.data.ScannerSettingsRepository
import de.ble1st.netzwerkzeug.ui.settings.AppSettingsRepository
import de.ble1st.netzwerkzeug.scanner.network.EsclClient
import de.ble1st.netzwerkzeug.scanner.network.EsclDiscovery
import de.ble1st.netzwerkzeug.scanner.ocr.TesseractEngine
import de.ble1st.netzwerkzeug.scanner.ocr.TrainedDataInstaller
import de.ble1st.netzwerkzeug.scanner.pdf.PdfExporter
import de.ble1st.netzwerkzeug.scanner.print.PrintLauncher
import de.ble1st.netzwerkzeug.scanner.session.ScanSessionStore
import de.ble1st.netzwerkzeug.tools.crypto.CertificateGenerator
import de.ble1st.netzwerkzeug.tools.crypto.CertificateImporter
import de.ble1st.netzwerkzeug.tools.crypto.CertificateStatusChecker
import de.ble1st.netzwerkzeug.tools.crypto.CsrGenerator
import de.ble1st.netzwerkzeug.tools.crypto.PasswordGenerator
import de.ble1st.netzwerkzeug.tools.crypto.VaultBackupCrypto
import de.ble1st.netzwerkzeug.tools.crypto.VaultKeyProvider
import de.ble1st.netzwerkzeug.tools.data.CaRootRepository
import de.ble1st.netzwerkzeug.tools.data.SavedTargetsRepository
import de.ble1st.netzwerkzeug.tools.data.VaultRepository
import de.ble1st.netzwerkzeug.tools.net.BandwidthTester
import de.ble1st.netzwerkzeug.tools.net.DnsClient
import de.ble1st.netzwerkzeug.tools.net.DnsLookup
import de.ble1st.netzwerkzeug.tools.net.DomainAnalyzer
import de.ble1st.netzwerkzeug.tools.net.HttpChecker
import de.ble1st.netzwerkzeug.tools.net.LanThroughputClient
import de.ble1st.netzwerkzeug.tools.net.LanThroughputServer
import de.ble1st.netzwerkzeug.tools.net.MdnsHostResolver
import de.ble1st.netzwerkzeug.tools.net.MtuDiscovery
import de.ble1st.netzwerkzeug.tools.net.NetworkConfigInspector
import de.ble1st.netzwerkzeug.tools.net.NetworkInterfaceInspector
import de.ble1st.netzwerkzeug.tools.net.NetworkScanHistoryRepository
import de.ble1st.netzwerkzeug.tools.net.NetworkScanner
import de.ble1st.netzwerkzeug.tools.net.NtpClient
import de.ble1st.netzwerkzeug.tools.net.PingMonitor
import de.ble1st.netzwerkzeug.tools.net.PingTool
import de.ble1st.netzwerkzeug.tools.net.PortScanner
import de.ble1st.netzwerkzeug.tools.net.QrCodeGenerator
import de.ble1st.netzwerkzeug.tools.net.SubnetCalculator
import de.ble1st.netzwerkzeug.tools.net.TlsInspector
import de.ble1st.netzwerkzeug.tools.net.TracerouteTool
import de.ble1st.netzwerkzeug.tools.net.VlsmPlanner
import de.ble1st.netzwerkzeug.tools.net.WakeOnLanSender
import de.ble1st.netzwerkzeug.tools.net.WhoisClient
import de.ble1st.netzwerkzeug.tools.net.WifiInfoProvider
import de.ble1st.netzwerkzeug.tools.net.WifiScanner
import de.ble1st.netzwerkzeug.tools.reference.CommandReferenceRepository
import de.ble1st.netzwerkzeug.tools.reference.SubnettingTrainerRepository

/**
 * Abhängigkeiten von Hand statt Hilt (Suite-Konvention: keine DI-Frameworks). Alles ist lazy und
 * lebt so lange wie der Prozess – dieselben Lebensdauern, die in Connectias `@Singleton` bzw.
 * ungescopte Hilt-Bindungen hatten. Zustandslose Werkzeuge werden ebenfalls nur einmal angelegt.
 */
// Hält nur den Application-Context (siehe init) – kein Activity-Leak.
@SuppressLint("StaticFieldLeak")
class AppGraph private constructor(val context: Context) {
    val database: AppDatabase get() = AppDatabase.get(context)

    // --- Einstellungen ---
    val appSettings by lazy { AppSettingsRepository(context) }

    // --- Netzwerk ---
    val pingTool by lazy { PingTool() }
    val pingMonitor by lazy { PingMonitor(pingTool) }
    val portScanner by lazy { PortScanner() }
    val tracerouteTool by lazy { TracerouteTool() }
    val dnsLookup by lazy { DnsLookup() }
    val dnsClient by lazy { DnsClient() }
    val domainAnalyzer by lazy { DomainAnalyzer(dnsClient) }
    val tlsInspector by lazy { TlsInspector() }
    val httpChecker by lazy { HttpChecker() }
    val whoisClient by lazy { WhoisClient() }
    val ntpClient by lazy { NtpClient() }
    val wakeOnLanSender by lazy { WakeOnLanSender() }
    val bandwidthTester by lazy { BandwidthTester() }
    val lanThroughputServer by lazy { LanThroughputServer() }
    val lanThroughputClient by lazy { LanThroughputClient() }
    val networkInterfaceInspector by lazy { NetworkInterfaceInspector() }
    val mtuDiscovery by lazy { MtuDiscovery(networkInterfaceInspector) }
    val networkConfigInspector by lazy { NetworkConfigInspector(context) }
    val wifiInfoProvider by lazy { WifiInfoProvider(context) }
    val wifiScanner by lazy { WifiScanner(context) }
    val subnetCalculator by lazy { SubnetCalculator() }
    val vlsmPlanner by lazy { VlsmPlanner(subnetCalculator) }
    val mdnsHostResolver by lazy { MdnsHostResolver(context) }
    val networkScanner by lazy { NetworkScanner(context, pingTool, subnetCalculator, mdnsHostResolver) }
    val networkScanHistory by lazy { NetworkScanHistoryRepository(database.networkHostDao()) }
    val qrCodeGenerator by lazy { QrCodeGenerator() }
    val savedTargets by lazy { SavedTargetsRepository(database.savedTargetDao()) }

    val publicIpLookup by lazy { PublicIpLookup() }

    // --- Sicherheits-Check (Ports & TLS) ---
    val auditEngine by lazy {
        AuditEngine(
            PortServiceCheck(),
            TlsAuditCheck(tlsInspector),
            HttpAuditCheck(),
            SshAuditCheck(),
            DnsAuditCheck(dnsClient),
        )
    }
    val auditRepository by lazy { AuditRepository(database.auditDao()) }

    // --- Referenz ---
    val commandReference by lazy { CommandReferenceRepository() }
    val subnettingTrainer by lazy { SubnettingTrainerRepository(subnetCalculator) }

    // --- Zugangsdaten & Zertifikate ---
    val passwordGenerator by lazy { PasswordGenerator() }
    val vaultRepository by lazy { VaultRepository(database.vaultDao(), VaultKeyProvider(), VaultBackupCrypto()) }
    val certificateGenerator by lazy { CertificateGenerator() }
    val csrGenerator by lazy { CsrGenerator() }
    val certificateImporter by lazy { CertificateImporter() }
    val certificateStatusChecker by lazy { CertificateStatusChecker() }
    val caRootRepository by lazy { CaRootRepository(database.caRootDao(), certificateGenerator) }

    // --- Dokumentenscanner ---
    val scanSessionStore by lazy { ScanSessionStore(context) }
    val scannerSettings by lazy { ScannerSettingsRepository(context) }
    val scanRepository by lazy {
        ScanRepository(database.scannerDao(), PdfExporter(), TesseractEngine(TrainedDataInstaller(context)), scannerSettings, context)
    }
    val printLauncher by lazy { PrintLauncher() }
    val esclDiscovery by lazy { EsclDiscovery(context) }
    val esclClient by lazy { EsclClient() }

    companion object {
        @Volatile
        private var instance: AppGraph? = null

        fun init(context: Context) {
            instance = AppGraph(context.applicationContext)
        }

        fun get(): AppGraph = checkNotNull(instance) { "AppGraph.init() fehlt" }
    }
}
