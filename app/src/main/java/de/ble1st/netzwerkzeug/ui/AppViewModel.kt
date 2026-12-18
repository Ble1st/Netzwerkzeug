package de.ble1st.netzwerkzeug.ui

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import de.ble1st.netzwerkzeug.AppGraph
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.scanner.ui.CameraCaptureViewModel
import de.ble1st.netzwerkzeug.scanner.ui.CornerAdjustViewModel
import de.ble1st.netzwerkzeug.scanner.ui.FilterPreviewViewModel
import de.ble1st.netzwerkzeug.scanner.ui.NetworkScanViewModel
import de.ble1st.netzwerkzeug.scanner.ui.PageListViewModel
import de.ble1st.netzwerkzeug.scanner.ui.ScanDetailViewModel
import de.ble1st.netzwerkzeug.scanner.ui.ScanHistoryViewModel
import de.ble1st.netzwerkzeug.scanner.ui.ScannerHomeViewModel
import de.ble1st.netzwerkzeug.tools.ui.BandwidthTesterViewModel
import de.ble1st.netzwerkzeug.tools.ui.CertificateGeneratorViewModel
import de.ble1st.netzwerkzeug.tools.ui.CommandReferenceViewModel
import de.ble1st.netzwerkzeug.tools.ui.DnsLookupViewModel
import de.ble1st.netzwerkzeug.tools.ui.DomainCheckViewModel
import de.ble1st.netzwerkzeug.tools.ui.HttpCheckViewModel
import de.ble1st.netzwerkzeug.tools.ui.LanThroughputViewModel
import de.ble1st.netzwerkzeug.tools.ui.MtuDiscoveryViewModel
import de.ble1st.netzwerkzeug.tools.ui.NetworkConfigViewModel
import de.ble1st.netzwerkzeug.tools.ui.NetworkInterfacesViewModel
import de.ble1st.netzwerkzeug.tools.ui.NetworkScannerViewModel
import de.ble1st.netzwerkzeug.tools.ui.NtpCheckViewModel
import de.ble1st.netzwerkzeug.tools.ui.PasswordGeneratorViewModel
import de.ble1st.netzwerkzeug.tools.ui.PingMonitorViewModel
import de.ble1st.netzwerkzeug.tools.ui.PingViewModel
import de.ble1st.netzwerkzeug.tools.ui.PortScanViewModel
import de.ble1st.netzwerkzeug.tools.ui.SubnetCalculatorViewModel
import de.ble1st.netzwerkzeug.tools.ui.SubnettingTrainerViewModel
import de.ble1st.netzwerkzeug.tools.ui.TracerouteViewModel
import de.ble1st.netzwerkzeug.tools.ui.VaultViewModel
import de.ble1st.netzwerkzeug.tools.ui.VlsmPlannerViewModel
import de.ble1st.netzwerkzeug.tools.ui.WakeOnLanViewModel
import de.ble1st.netzwerkzeug.tools.ui.WhoisViewModel
import de.ble1st.netzwerkzeug.tools.ui.WifiInfoViewModel
import de.ble1st.netzwerkzeug.tools.ui.WifiQrViewModel
import de.ble1st.netzwerkzeug.ui.settings.SettingsViewModel
import de.ble1st.netzwerkzeug.audit.ui.AuditViewModel
import de.ble1st.netzwerkzeug.devices.ui.DeviceDetailViewModel
import de.ble1st.netzwerkzeug.devices.ui.PublicIpViewModel

/**
 * Ersatz für `hiltViewModel()`: eine Factory, die jedes ViewModel der App aus dem [AppGraph] baut.
 * Neue ViewModels hier eintragen – ein fehlender Eintrag fällt beim ersten Öffnen des Screens als
 * klare Exception (mit Log-Zeile) auf, nicht als stiller Fehler.
 */
object AppViewModelFactory : ViewModelProvider.Factory {
    private const val TAG = "VmFactory"

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
        val g = AppGraph.get()
        val vm: ViewModel = when (modelClass) {
            // Netzwerk-Diagnose
            PingViewModel::class.java -> PingViewModel(g.pingTool, g.savedTargets)
            PingMonitorViewModel::class.java -> PingMonitorViewModel(g.pingMonitor)
            PortScanViewModel::class.java -> PortScanViewModel(g.portScanner, g.savedTargets)
            TracerouteViewModel::class.java -> TracerouteViewModel(g.tracerouteTool)
            MtuDiscoveryViewModel::class.java -> MtuDiscoveryViewModel(g.mtuDiscovery)
            DnsLookupViewModel::class.java -> DnsLookupViewModel(g.dnsLookup)
            DomainCheckViewModel::class.java -> DomainCheckViewModel(g.domainAnalyzer, g.tlsInspector)
            HttpCheckViewModel::class.java -> HttpCheckViewModel(g.httpChecker)
            WhoisViewModel::class.java -> WhoisViewModel(g.whoisClient)
            NtpCheckViewModel::class.java -> NtpCheckViewModel(g.ntpClient)
            WakeOnLanViewModel::class.java -> WakeOnLanViewModel(g.wakeOnLanSender, g.savedTargets)
            BandwidthTesterViewModel::class.java -> BandwidthTesterViewModel(g.bandwidthTester)
            LanThroughputViewModel::class.java -> LanThroughputViewModel(g.lanThroughputServer, g.lanThroughputClient, g.networkConfigInspector)
            NetworkInterfacesViewModel::class.java -> NetworkInterfacesViewModel(g.networkInterfaceInspector)
            NetworkConfigViewModel::class.java -> NetworkConfigViewModel(g.networkConfigInspector)
            WifiInfoViewModel::class.java -> WifiInfoViewModel(g.context, g.wifiScanner, g.wifiInfoProvider)
            // Geräte im LAN
            NetworkScannerViewModel::class.java -> NetworkScannerViewModel(g.networkScanner, g.networkScanHistory, g.networkConfigInspector)
            DeviceDetailViewModel::class.java -> DeviceDetailViewModel(extras.createSavedStateHandle(), g.portScanner, g.pingTool, g.dnsLookup)
            PublicIpViewModel::class.java -> PublicIpViewModel(g.publicIpLookup)
            // Rechner & Referenz
            SubnetCalculatorViewModel::class.java -> SubnetCalculatorViewModel(g.subnetCalculator)
            VlsmPlannerViewModel::class.java -> VlsmPlannerViewModel(g.vlsmPlanner)
            SubnettingTrainerViewModel::class.java -> SubnettingTrainerViewModel(g.subnettingTrainer)
            CommandReferenceViewModel::class.java -> CommandReferenceViewModel(g.commandReference)
            WifiQrViewModel::class.java -> WifiQrViewModel(g.qrCodeGenerator)
            // Einstellungen
            SettingsViewModel::class.java -> SettingsViewModel(g.appSettings)
            // Zugangsdaten & Zertifikate
            PasswordGeneratorViewModel::class.java -> PasswordGeneratorViewModel(g.passwordGenerator, g.vaultRepository)
            VaultViewModel::class.java -> VaultViewModel(g.vaultRepository)
            CertificateGeneratorViewModel::class.java -> CertificateGeneratorViewModel(
                g.certificateGenerator,
                g.caRootRepository,
                g.csrGenerator,
                g.certificateImporter,
                g.certificateStatusChecker,
            )
            // Sicherheits-Check
            AuditViewModel::class.java -> AuditViewModel(g.auditEngine, g.auditRepository)
            // Dokumentenscanner
            ScannerHomeViewModel::class.java -> ScannerHomeViewModel(g.scannerSettings)
            CameraCaptureViewModel::class.java -> CameraCaptureViewModel(g.context, g.scanSessionStore)
            CornerAdjustViewModel::class.java -> CornerAdjustViewModel(g.scanSessionStore)
            FilterPreviewViewModel::class.java -> FilterPreviewViewModel(g.scanSessionStore)
            PageListViewModel::class.java -> PageListViewModel(g.scanSessionStore, g.scanRepository)
            ScanHistoryViewModel::class.java -> ScanHistoryViewModel(g.scanRepository)
            ScanDetailViewModel::class.java -> ScanDetailViewModel(extras.createSavedStateHandle(), g.scanRepository, g.printLauncher, g.scanSessionStore)
            NetworkScanViewModel::class.java -> NetworkScanViewModel(g.esclDiscovery, g.esclClient, g.scanSessionStore)
            else -> {
                TLog.e(TAG, "Kein Eintrag für ${modelClass.name}")
                throw IllegalArgumentException("Unbekanntes ViewModel: ${modelClass.name}")
            }
        }
        TLog.d(TAG, "ViewModel erzeugt: ${modelClass.simpleName}")
        return vm as T
    }
}

/** Drop-in für `hiltViewModel()`. */
@Composable
inline fun <reified VM : ViewModel> appViewModel(key: String? = null): VM =
    viewModel(key = key, factory = AppViewModelFactory)
