package de.ble1st.netzwerkzeug.tools.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Https
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Policy
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Router
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.ble1st.netzwerkzeug.R

private data class FisiTool(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
    val enabled: Boolean = true,
)

private data class FisiCategory(
    val title: String,
    val tools: List<FisiTool>,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLogs: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAudit: () -> Unit,
    onOpenDocumentScanner: () -> Unit,
    onOpenPing: () -> Unit,
    onOpenPortScan: () -> Unit,
    onOpenDns: () -> Unit,
    onOpenWifiInfo: () -> Unit,
    onOpenInterfaces: () -> Unit,
    onOpenSubnetCalculator: () -> Unit,
    onOpenTraceroute: () -> Unit,
    onOpenHttpCheck: () -> Unit,
    onOpenBandwidthTester: () -> Unit,
    onOpenDomainCheck: () -> Unit,
    onOpenNetworkScanner: () -> Unit,
    onOpenNtpCheck: () -> Unit,
    onOpenWhois: () -> Unit,
    onOpenMtuDiscovery: () -> Unit,
    onOpenWakeOnLan: () -> Unit,
    onOpenNetworkConfig: () -> Unit,
    onOpenPingMonitor: () -> Unit,
    onOpenLanThroughput: () -> Unit,
    onOpenCommandReference: () -> Unit,
    onOpenPasswordGenerator: () -> Unit,
    onOpenCertificateGenerator: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenWifiQr: () -> Unit,
    onOpenVlsmPlanner: () -> Unit,
    onOpenSubnettingTrainer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val categories = listOf(
        FisiCategory(
            title = stringResource(R.string.home_category_devices),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.DeviceHub,
                    title = stringResource(R.string.fisi_tool_scanner_title),
                    subtitle = stringResource(R.string.fisi_tool_scanner_subtitle),
                    onClick = onOpenNetworkScanner,
                ),
                FisiTool(
                    icon = Icons.Filled.Shield,
                    title = stringResource(R.string.audit_title),
                    subtitle = stringResource(R.string.audit_subtitle),
                    onClick = onOpenAudit,
                ),
            ),
        ),
        FisiCategory(
            title = stringResource(R.string.home_category_documents),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.DocumentScanner,
                    title = stringResource(R.string.home_scanner_title),
                    subtitle = stringResource(R.string.home_scanner_subtitle),
                    onClick = onOpenDocumentScanner,
                ),
            ),
        ),
        FisiCategory(
            title = stringResource(R.string.fisi_category_diagnose),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.NetworkCheck,
                    title = stringResource(R.string.fisi_tool_ping_title),
                    subtitle = stringResource(R.string.fisi_tool_ping_subtitle),
                    onClick = onOpenPing,
                ),
                FisiTool(
                    icon = Icons.Filled.Search,
                    title = stringResource(R.string.fisi_tool_portscan_title),
                    subtitle = stringResource(R.string.fisi_tool_portscan_subtitle),
                    onClick = onOpenPortScan,
                ),
                FisiTool(
                    icon = Icons.AutoMirrored.Filled.AltRoute,
                    title = stringResource(R.string.fisi_tool_traceroute_title),
                    subtitle = stringResource(R.string.fisi_tool_traceroute_subtitle),
                    onClick = onOpenTraceroute,
                ),
                FisiTool(
                    icon = Icons.Filled.Straighten,
                    title = stringResource(R.string.fisi_tool_mtu_title),
                    subtitle = stringResource(R.string.fisi_tool_mtu_subtitle),
                    onClick = onOpenMtuDiscovery,
                ),
                FisiTool(
                    icon = Icons.Filled.Speed,
                    title = stringResource(R.string.fisi_tool_bandwidth_title),
                    subtitle = stringResource(R.string.fisi_tool_bandwidth_subtitle_disabled),
                    onClick = onOpenBandwidthTester,
                    enabled = false,
                ),
                FisiTool(
                    icon = Icons.Filled.MonitorHeart,
                    title = stringResource(R.string.fisi_tool_pingmonitor_title),
                    subtitle = stringResource(R.string.fisi_tool_pingmonitor_subtitle),
                    onClick = onOpenPingMonitor,
                ),
                FisiTool(
                    icon = Icons.Filled.SwapVert,
                    title = stringResource(R.string.fisi_tool_lanthroughput_title),
                    subtitle = stringResource(R.string.fisi_tool_lanthroughput_subtitle),
                    onClick = onOpenLanThroughput,
                ),
            ),
        ),
        FisiCategory(
            title = stringResource(R.string.fisi_category_security),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.Dns,
                    title = stringResource(R.string.fisi_tool_dns_title),
                    subtitle = stringResource(R.string.fisi_tool_dns_subtitle),
                    onClick = onOpenDns,
                ),
                FisiTool(
                    icon = Icons.Filled.Shield,
                    title = stringResource(R.string.fisi_tool_domaincheck_title),
                    subtitle = stringResource(R.string.fisi_tool_domaincheck_subtitle),
                    onClick = onOpenDomainCheck,
                ),
                FisiTool(
                    icon = Icons.Filled.Https,
                    title = stringResource(R.string.fisi_tool_httpcheck_title),
                    subtitle = stringResource(R.string.fisi_tool_httpcheck_subtitle),
                    onClick = onOpenHttpCheck,
                ),
                FisiTool(
                    icon = Icons.Filled.Badge,
                    title = stringResource(R.string.fisi_tool_whois_title),
                    subtitle = stringResource(R.string.fisi_tool_whois_subtitle),
                    onClick = onOpenWhois,
                ),
                FisiTool(
                    icon = Icons.Filled.Key,
                    title = stringResource(R.string.fisi_tool_passwordgen_title),
                    subtitle = stringResource(R.string.fisi_tool_passwordgen_subtitle),
                    onClick = onOpenPasswordGenerator,
                ),
                FisiTool(
                    icon = Icons.Filled.Policy,
                    title = stringResource(R.string.fisi_tool_certgen_title),
                    subtitle = stringResource(R.string.fisi_tool_certgen_subtitle),
                    onClick = onOpenCertificateGenerator,
                ),
                FisiTool(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.fisi_tool_vault_title),
                    subtitle = stringResource(R.string.fisi_tool_vault_subtitle),
                    onClick = onOpenVault,
                ),
            ),
        ),
        FisiCategory(
            title = stringResource(R.string.fisi_category_wlan),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.Wifi,
                    title = stringResource(R.string.fisi_tool_wifi_title),
                    subtitle = stringResource(R.string.fisi_tool_wifi_subtitle),
                    onClick = onOpenWifiInfo,
                ),
                FisiTool(
                    icon = Icons.Filled.SettingsEthernet,
                    title = stringResource(R.string.fisi_tool_interfaces_title),
                    subtitle = stringResource(R.string.fisi_tool_interfaces_subtitle),
                    onClick = onOpenInterfaces,
                ),
                FisiTool(
                    icon = Icons.Filled.Calculate,
                    title = stringResource(R.string.fisi_tool_subnet_title),
                    subtitle = stringResource(R.string.fisi_tool_subnet_subtitle),
                    onClick = onOpenSubnetCalculator,
                ),
                FisiTool(
                    icon = Icons.Filled.Router,
                    title = stringResource(R.string.fisi_tool_networkconfig_title),
                    subtitle = stringResource(R.string.fisi_tool_networkconfig_subtitle),
                    onClick = onOpenNetworkConfig,
                ),
                FisiTool(
                    icon = Icons.Filled.QrCode,
                    title = stringResource(R.string.fisi_tool_wifiqr_title),
                    subtitle = stringResource(R.string.fisi_tool_wifiqr_subtitle),
                    onClick = onOpenWifiQr,
                ),
                FisiTool(
                    icon = Icons.AutoMirrored.Filled.CallSplit,
                    title = stringResource(R.string.fisi_tool_vlsm_title),
                    subtitle = stringResource(R.string.fisi_tool_vlsm_subtitle),
                    onClick = onOpenVlsmPlanner,
                ),
                FisiTool(
                    icon = Icons.Filled.School,
                    title = stringResource(R.string.fisi_tool_subnettrainer_title),
                    subtitle = stringResource(R.string.fisi_tool_subnettrainer_subtitle),
                    onClick = onOpenSubnettingTrainer,
                ),
            ),
        ),
        FisiCategory(
            title = stringResource(R.string.fisi_category_misc),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.Schedule,
                    title = stringResource(R.string.fisi_tool_ntp_title),
                    subtitle = stringResource(R.string.fisi_tool_ntp_subtitle),
                    onClick = onOpenNtpCheck,
                ),
                FisiTool(
                    icon = Icons.Filled.Bolt,
                    title = stringResource(R.string.fisi_tool_wol_title),
                    subtitle = stringResource(R.string.fisi_tool_wol_subtitle),
                    onClick = onOpenWakeOnLan,
                ),
            ),
        ),
        FisiCategory(
            title = stringResource(R.string.fisi_category_reference),
            tools = listOf(
                FisiTool(
                    icon = Icons.Filled.Terminal,
                    title = stringResource(R.string.fisi_tool_commands_title),
                    subtitle = stringResource(R.string.fisi_tool_commands_subtitle),
                    onClick = onOpenCommandReference,
                ),
            ),
        ),
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                    }
                    IconButton(onClick = onOpenLogs) {
                        Icon(Icons.AutoMirrored.Filled.ReceiptLong, contentDescription = stringResource(R.string.logs_title))
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(categories) { category ->
                CategorySection(category)
            }
        }
    }
}

@Composable
private fun CategorySection(category: FisiCategory) {
    Column {
        Text(
            text = category.title,
            style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 0.5.sp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
        )
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column {
                category.tools.forEachIndexed { index, tool ->
                    ToolRow(tool)
                    if (index != category.tools.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolRow(tool: FisiTool) {
    val contentAlpha = if (tool.enabled) 1f else 0.5f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = tool.enabled, onClick = tool.onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    if (tool.enabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = tool.icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (tool.enabled) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha)
                },
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tool.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
            )
            Text(
                text = tool.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
        )
    }
}
