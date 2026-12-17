package de.ble1st.netzwerkzeug.ui.nav

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import de.ble1st.netzwerkzeug.audit.ui.AuditScreen
import de.ble1st.netzwerkzeug.devices.ui.DeviceDetailScreen
import de.ble1st.netzwerkzeug.devices.ui.DeviceDetailViewModel
import de.ble1st.netzwerkzeug.log.TLog
import de.ble1st.netzwerkzeug.scanner.ui.CameraCaptureScreen
import de.ble1st.netzwerkzeug.scanner.ui.CornerAdjustScreen
import de.ble1st.netzwerkzeug.scanner.ui.FilterPreviewScreen
import de.ble1st.netzwerkzeug.scanner.ui.NetworkScanScreen
import de.ble1st.netzwerkzeug.scanner.ui.PageListScreen
import de.ble1st.netzwerkzeug.scanner.ui.ScanDetailScreen
import de.ble1st.netzwerkzeug.scanner.ui.ScanHistoryScreen
import de.ble1st.netzwerkzeug.scanner.ui.ScannerHomeScreen
import de.ble1st.netzwerkzeug.tools.ui.BandwidthTesterScreen
import de.ble1st.netzwerkzeug.tools.ui.CertificateGeneratorScreen
import de.ble1st.netzwerkzeug.tools.ui.CommandReferenceScreen
import de.ble1st.netzwerkzeug.tools.ui.DnsLookupScreen
import de.ble1st.netzwerkzeug.tools.ui.DomainCheckScreen
import de.ble1st.netzwerkzeug.tools.ui.HomeScreen
import de.ble1st.netzwerkzeug.tools.ui.HttpCheckScreen
import de.ble1st.netzwerkzeug.tools.ui.LanThroughputScreen
import de.ble1st.netzwerkzeug.tools.ui.MtuDiscoveryScreen
import de.ble1st.netzwerkzeug.tools.ui.NetworkConfigScreen
import de.ble1st.netzwerkzeug.tools.ui.NetworkInterfacesScreen
import de.ble1st.netzwerkzeug.tools.ui.NetworkScannerScreen
import de.ble1st.netzwerkzeug.tools.ui.NtpCheckScreen
import de.ble1st.netzwerkzeug.tools.ui.PasswordGeneratorScreen
import de.ble1st.netzwerkzeug.tools.ui.PingMonitorScreen
import de.ble1st.netzwerkzeug.tools.ui.PingScreen
import de.ble1st.netzwerkzeug.tools.ui.PortScanScreen
import de.ble1st.netzwerkzeug.tools.ui.SubnetCalculatorScreen
import de.ble1st.netzwerkzeug.tools.ui.SubnettingTrainerScreen
import de.ble1st.netzwerkzeug.tools.ui.TracerouteScreen
import de.ble1st.netzwerkzeug.tools.ui.VaultScreen
import de.ble1st.netzwerkzeug.tools.ui.VlsmPlannerScreen
import de.ble1st.netzwerkzeug.tools.ui.WakeOnLanScreen
import de.ble1st.netzwerkzeug.tools.ui.WhoisScreen
import de.ble1st.netzwerkzeug.tools.ui.WifiInfoScreen
import de.ble1st.netzwerkzeug.tools.ui.WifiQrScreen
import de.ble1st.netzwerkzeug.ui.logs.LogsScreen
import de.ble1st.netzwerkzeug.ui.settings.LizenzScreen
import de.ble1st.netzwerkzeug.ui.settings.SettingsScreen

private object Route {
    const val HOME = "home"
    const val LOGS = "logs"
    const val SETTINGS = "settings"
    const val LIZENZEN = "lizenzen"
    const val PING = "ping"
    const val PORT_SCAN = "portscan"
    const val DNS = "dns"
    const val WIFI = "wifi"
    const val INTERFACES = "interfaces"
    const val SUBNET = "subnet"
    const val TRACEROUTE = "traceroute"
    const val HTTP_CHECK = "httpcheck"
    const val BANDWIDTH = "bandwidth"
    const val DOMAIN_CHECK = "domaincheck"
    const val DEVICES = "devices"
    const val DEVICE_DETAIL = "devices/detail?${DeviceDetailViewModel.ARG_IP}={ip}&${DeviceDetailViewModel.ARG_HOST}={host}&${DeviceDetailViewModel.ARG_GATEWAY}={gateway}"
    const val NTP = "ntp"
    const val WHOIS = "whois"
    const val MTU = "mtu"
    const val WOL = "wol"
    const val NETWORK_CONFIG = "networkconfig"
    const val PING_MONITOR = "pingmonitor"
    const val LAN_THROUGHPUT = "lanthroughput"
    const val COMMANDS = "commands"
    const val PASSWORD_GENERATOR = "passwordgen" // nosemgrep
    const val VAULT = "vault"
    const val CERT_GENERATOR = "certgen"
    const val WIFI_QR = "wifiqr"
    const val VLSM = "vlsm"
    const val SUBNET_TRAINER = "subnettrainer"
    const val AUDIT = "audit?target={target}"
    const val SCANNER_HOME = "scanner/home"
    const val SCANNER_CAPTURE = "scanner/capture"
    const val SCANNER_CORNER_ADJUST = "scanner/corner"
    const val SCANNER_FILTER_PREVIEW = "scanner/filter"
    const val SCANNER_PAGE_LIST = "scanner/pages"
    const val SCANNER_NETWORK = "scanner/network"
    const val SCANNER_HISTORY = "scanner/history"
    const val SCANNER_DETAIL = "scanner/detail/{documentId}"

    fun scannerDetail(documentId: Long) = "scanner/detail/$documentId"
    fun audit(target: String? = null) = "audit?target=${Uri.encode(target.orEmpty())}"
    fun deviceDetail(ip: String, host: String?, gateway: Boolean) =
        "devices/detail?${DeviceDetailViewModel.ARG_IP}=${Uri.encode(ip)}&${DeviceDetailViewModel.ARG_HOST}=${Uri.encode(host.orEmpty())}&${DeviceDetailViewModel.ARG_GATEWAY}=$gateway"
}

@Composable
fun AppNavHost(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            TLog.d("Nav", "→ ${destination.route}")
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
    val back: () -> Unit = { navController.popBackStack() }
    fun go(route: String): () -> Unit = { navController.navigate(route) }

    NavHost(navController = navController, startDestination = Route.HOME, modifier = modifier) {
        composable(Route.HOME) {
            HomeScreen(
                onOpenLogs = go(Route.LOGS),
                onOpenSettings = go(Route.SETTINGS),
                onOpenAudit = go(Route.audit()),
                onOpenDocumentScanner = go(Route.SCANNER_HOME),
                onOpenPing = go(Route.PING),
                onOpenPortScan = go(Route.PORT_SCAN),
                onOpenDns = go(Route.DNS),
                onOpenWifiInfo = go(Route.WIFI),
                onOpenInterfaces = go(Route.INTERFACES),
                onOpenSubnetCalculator = go(Route.SUBNET),
                onOpenTraceroute = go(Route.TRACEROUTE),
                onOpenHttpCheck = go(Route.HTTP_CHECK),
                onOpenBandwidthTester = go(Route.BANDWIDTH),
                onOpenDomainCheck = go(Route.DOMAIN_CHECK),
                onOpenNetworkScanner = go(Route.DEVICES),
                onOpenNtpCheck = go(Route.NTP),
                onOpenWhois = go(Route.WHOIS),
                onOpenMtuDiscovery = go(Route.MTU),
                onOpenWakeOnLan = go(Route.WOL),
                onOpenNetworkConfig = go(Route.NETWORK_CONFIG),
                onOpenPingMonitor = go(Route.PING_MONITOR),
                onOpenLanThroughput = go(Route.LAN_THROUGHPUT),
                onOpenCommandReference = go(Route.COMMANDS),
                onOpenPasswordGenerator = go(Route.PASSWORD_GENERATOR),
                onOpenCertificateGenerator = go(Route.CERT_GENERATOR),
                onOpenVault = go(Route.VAULT),
                onOpenWifiQr = go(Route.WIFI_QR),
                onOpenVlsmPlanner = go(Route.VLSM),
                onOpenSubnettingTrainer = go(Route.SUBNET_TRAINER),
            )
        }
        composable(Route.LOGS) { LogsScreen(onBack = back) }
        composable(Route.SETTINGS) { SettingsScreen(onBack = back, onOpenLizenzen = go(Route.LIZENZEN)) }
        composable(Route.LIZENZEN) { LizenzScreen(onBack = back) }
        composable(Route.PING) { PingScreen(onBack = back) }
        composable(Route.PORT_SCAN) { PortScanScreen(onBack = back) }
        composable(Route.DNS) { DnsLookupScreen(onBack = back) }
        composable(Route.WIFI) { WifiInfoScreen(onBack = back) }
        composable(Route.INTERFACES) { NetworkInterfacesScreen(onBack = back) }
        composable(Route.SUBNET) { SubnetCalculatorScreen(onBack = back) }
        composable(Route.TRACEROUTE) { TracerouteScreen(onBack = back) }
        composable(Route.HTTP_CHECK) { HttpCheckScreen(onBack = back) }
        composable(Route.BANDWIDTH) { BandwidthTesterScreen(onBack = back) }
        composable(Route.DOMAIN_CHECK) { DomainCheckScreen(onBack = back) }
        composable(Route.DEVICES) {
            NetworkScannerScreen(
                onBack = back,
                onOpenHost = { ip, host, gateway -> navController.navigate(Route.deviceDetail(ip, host, gateway)) },
            )
        }
        composable(
            Route.DEVICE_DETAIL,
            arguments = listOf(
                navArgument(DeviceDetailViewModel.ARG_IP) { type = NavType.StringType },
                navArgument(DeviceDetailViewModel.ARG_HOST) { type = NavType.StringType; defaultValue = "" },
                navArgument(DeviceDetailViewModel.ARG_GATEWAY) { type = NavType.BoolType; defaultValue = false },
            ),
        ) {
            DeviceDetailScreen(onBack = back, onOpenSecurityCheck = { ip -> navController.navigate(Route.audit(ip)) })
        }
        composable(Route.NTP) { NtpCheckScreen(onBack = back) }
        composable(Route.WHOIS) { WhoisScreen(onBack = back) }
        composable(Route.MTU) { MtuDiscoveryScreen(onBack = back) }
        composable(Route.WOL) { WakeOnLanScreen(onBack = back) }
        composable(Route.NETWORK_CONFIG) { NetworkConfigScreen(onBack = back) }
        composable(Route.PING_MONITOR) { PingMonitorScreen(onBack = back) }
        composable(Route.LAN_THROUGHPUT) { LanThroughputScreen(onBack = back) }
        composable(Route.COMMANDS) { CommandReferenceScreen(onBack = back) }
        composable(Route.PASSWORD_GENERATOR) { PasswordGeneratorScreen(onBack = back, onOpenVault = go(Route.VAULT)) }
        composable(Route.VAULT) { VaultScreen(onBack = back) }
        composable(Route.CERT_GENERATOR) { CertificateGeneratorScreen(onBack = back) }
        composable(Route.WIFI_QR) { WifiQrScreen(onBack = back) }
        composable(Route.VLSM) { VlsmPlannerScreen(onBack = back) }
        composable(Route.SUBNET_TRAINER) { SubnettingTrainerScreen(onBack = back) }
        composable(
            Route.AUDIT,
            arguments = listOf(navArgument("target") { type = NavType.StringType; defaultValue = "" }),
        ) { entry ->
            AuditScreen(onBack = back, initialTarget = entry.arguments?.getString("target"))
        }
        composable(Route.SCANNER_HOME) {
            ScannerHomeScreen(
                onBack = back,
                // Erst die (leere) Seitenliste, nicht die Kamera: so bleibt genau eine Seitenliste
                // auf dem Back-Stack, egal wie viele Seiten hinzukommen (siehe Connectias).
                onOpenNewScan = go(Route.SCANNER_PAGE_LIST),
                onOpenNetworkScan = go(Route.SCANNER_NETWORK),
                onOpenHistory = go(Route.SCANNER_HISTORY),
            )
        }
        composable(Route.SCANNER_CAPTURE) {
            CameraCaptureScreen(onBack = back, onCaptured = go(Route.SCANNER_CORNER_ADJUST))
        }
        composable(Route.SCANNER_CORNER_ADJUST) {
            CornerAdjustScreen(onBack = back, onConfirmed = go(Route.SCANNER_FILTER_PREVIEW))
        }
        composable(Route.SCANNER_FILTER_PREVIEW) {
            FilterPreviewScreen(
                onBack = back,
                onConfirmed = { navController.popBackStack(Route.SCANNER_PAGE_LIST, inclusive = false) },
            )
        }
        composable(Route.SCANNER_PAGE_LIST) {
            PageListScreen(
                onBack = { navController.popBackStack(Route.SCANNER_HOME, inclusive = false) },
                onAddPage = go(Route.SCANNER_CAPTURE),
                onOpenNetworkScan = go(Route.SCANNER_NETWORK),
                onFinished = { documentId ->
                    navController.navigate(Route.scannerDetail(documentId)) { popUpTo(Route.SCANNER_HOME) }
                },
            )
        }
        composable(Route.SCANNER_NETWORK) {
            NetworkScanScreen(
                onBack = back,
                onFinished = {
                    navController.navigate(Route.SCANNER_PAGE_LIST) {
                        popUpTo(Route.SCANNER_HOME)
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Route.SCANNER_HISTORY) {
            ScanHistoryScreen(onBack = back, onOpenDocument = { id -> navController.navigate(Route.scannerDetail(id)) })
        }
        composable(
            Route.SCANNER_DETAIL,
            arguments = listOf(navArgument("documentId") { type = NavType.LongType }),
        ) {
            ScanDetailScreen(onBack = back, onDeleted = back, onAddPages = go(Route.SCANNER_CAPTURE))
        }
    }
}
