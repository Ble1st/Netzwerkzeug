package de.ble1st.netzwerkzeug.log

import android.app.ActivityManager
import android.app.Application
import android.content.pm.ApplicationInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Process
import java.util.Locale
import java.util.TimeZone

/** Alles über Gerät, Build und Netzwerk-Stand, was beim Lesen eines Logs von deinem Telefon zählt. */
object SessionHeader {
    private const val TAG = "session"

    fun log(app: Application) {
        val pm = app.packageManager
        val pkg = pm.getPackageInfo(app.packageName, 0)
        val debuggable = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val am = app.getSystemService(ActivityManager::class.java)
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val display = app.resources.displayMetrics
        val network = runCatching { describeNetwork(app) }.getOrElse { "nicht lesbar: $it" }

        TLog.i(TAG, buildString {
            appendLine("===== Netzwerkzeug Sitzung ${LogSystem.sessionId} =====")
            appendLine("App: ${app.packageName} ${pkg.versionName} (Code ${pkg.longVersionCode}), debuggable=$debuggable, targetSdk=${app.applicationInfo.targetSdkVersion}")
            appendLine("Installiert: ${pkg.firstInstallTime.asDate()}, aktualisiert: ${pkg.lastUpdateTime.asDate()}")
            appendLine("Gerät: ${Build.MANUFACTURER} ${Build.MODEL} (brand=${Build.BRAND}, device=${Build.DEVICE}, product=${Build.PRODUCT}, hardware=${Build.HARDWARE})")
            appendLine("SoC: ${Build.SOC_MANUFACTURER} ${Build.SOC_MODEL}, ABIs=${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine("Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}), Patch ${Build.VERSION.SECURITY_PATCH}, Build ${Build.VERSION.INCREMENTAL}")
            appendLine("Fingerprint: ${Build.FINGERPRINT}")
            appendLine("Speicher: RAM gesamt=${mem.totalMem / 1_048_576} MB, frei=${mem.availMem / 1_048_576} MB, lowRam=${am.isLowRamDevice}")
            appendLine("Display: ${display.widthPixels}x${display.heightPixels} px, density=${display.density}")
            appendLine("Prozess: pid=${Process.myPid()}, uid=${Process.myUid()}, name=${Application.getProcessName()}")
            appendLine("Locale: ${Locale.getDefault()}, Zeitzone: ${TimeZone.getDefault().id}")
            appendLine("--- Netzwerk ---")
            appendLine(network)
            appendLine("--- Log ---")
            appendLine("dir=${LogSystem.logDir}, Datei=${LogSystem.currentLogFile()?.name}, Level=${LogSystem.level()}, logcat-Spiegel=${TLog.mirrorToLogcat}")
            append("Beim Start aufgeräumt (Verzeichnis > ${LogSystem.MAX_DIR_BYTES / 1_048_576} MiB): ${LogSystem.lastPruned.ifEmpty { listOf("nichts") }.joinToString()}")
        })
    }

    /** Aktives Netz: Transport, Adressen, Gateway, DNS – ohne SSID (die braucht Standort-Recht). */
    private fun describeNetwork(app: Application): String {
        val cm = app.getSystemService(ConnectivityManager::class.java)
        val active = cm.activeNetwork ?: return "kein aktives Netz"
        val caps = cm.getNetworkCapabilities(active)
        val link = cm.getLinkProperties(active)
        val transports = buildList {
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) add("WLAN")
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) add("Mobil")
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) add("Ethernet")
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) add("VPN")
        }
        return buildString {
            appendLine("Transport: ${transports.ifEmpty { listOf("?") }.joinToString()}, validiert=${caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)}, getaktet=${caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false}")
            appendLine("Interface: ${link?.interfaceName}, MTU=${link?.mtu}")
            appendLine("Adressen: ${link?.linkAddresses?.joinToString()}")
            appendLine("Routen: ${link?.routes?.filter { it.isDefaultRoute }?.joinToString { "${it.gateway}" }}")
            append("DNS: ${link?.dnsServers?.joinToString { it.hostAddress ?: "?" }}, privates DNS=${link?.isPrivateDnsActive} (${link?.privateDnsServerName})")
        }
    }

    private fun Long.asDate(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(java.util.Date(this))
}
