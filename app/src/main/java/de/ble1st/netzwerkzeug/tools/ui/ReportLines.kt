package de.ble1st.netzwerkzeug.tools.ui

import de.ble1st.netzwerkzeug.tools.net.DnsLookupResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Text-Zeilen für die PDF-Berichte der einzelnen Werkzeuge – eine Funktion je UI-Zustand, damit
 * jeder Screen nur `ReportPdfAction(title, enabled) { xxxReportLines(uiState) }` braucht.
 */
private fun ms(v: Double?): String = v?.let { "%.1f ms".format(Locale.GERMANY, it) } ?: "–"
private fun time(millis: Long): String = SimpleDateFormat("dd.MM.yyyy HH:mm:ss.SSS", Locale.GERMANY).format(Date(millis))

internal fun pingReportLines(s: PingUiState): List<String> = listOf("Ziel: ${s.host}", "") + s.output

internal fun pingMonitorReportLines(s: PingMonitorUiState): List<String> = buildList {
    add("Ziel: ${s.host}")
    val lossPct = if (s.sentCount > 0) 100.0 * s.lostCount / s.sentCount else 0.0
    add("Gesendet: ${s.sentCount}, verloren: ${s.lostCount} (${"%.1f".format(Locale.GERMANY, lossPct)} %)")
    add("Min/Ø/Max: ${ms(s.minMs)} / ${ms(s.avgMs)} / ${ms(s.maxMs)}")
    add("")
    s.samples.forEach { add("${time(it.timestampMs)}  ${it.latencyMs?.let(::ms) ?: "verloren"}") }
}

internal fun tracerouteReportLines(s: TracerouteUiState): List<String> =
    listOf("Ziel: ${s.host}", "") + s.hops.map { hop ->
        "%2d  %-40s %s%s".format(hop.ttl, hop.address ?: "*", ms(hop.timeMs), if (hop.reachedDestination) "  (Ziel)" else "")
    }

internal fun mtuReportLines(s: MtuUiState): List<String> = listOf(
    "Ziel: ${s.host}",
    "Path-MTU: ${s.pathMtu?.let { "$it Bytes" } ?: "nicht ermittelt"}",
)

internal fun dnsReportLines(s: DnsLookupUiState): List<String> = listOf("Eingabe: ${s.input}", "") + when (val r = s.result) {
    is DnsLookupResult.Forward -> r.addresses
    is DnsLookupResult.Reverse -> listOf("PTR: ${r.hostname}")
    is DnsLookupResult.Error -> listOf("Fehler: ${r.message}")
    null -> emptyList()
}

internal fun httpCheckReportLines(s: HttpCheckUiState): List<String> = buildList {
    add("URL: ${s.url}")
    val r = s.result ?: return@buildList
    r.error?.let { add("Fehler: $it") }
    add("Antwortzeit: ${r.responseTimeMs} ms")
    add("")
    add("Weiterleitungen:")
    r.hops.forEach { add("  ${it.statusCode}  ${it.url}${it.location?.let { l -> " → $l" } ?: ""}") }
    r.tlsInfo?.let {
        add("")
        add("Zertifikat:")
        add("  Subjekt: ${it.subject}")
        add("  Aussteller: ${it.issuer}")
        add("  Gültig: ${it.validFrom} – ${it.validUntil}")
    }
}

internal fun whoisReportLines(s: WhoisUiState): List<String> = listOf("Domain: ${s.domain}", "") + s.result.lines()

internal fun ntpReportLines(s: NtpUiState): List<String> = buildList {
    add("Server: ${s.server}")
    val r = s.result
    if (r == null) {
        add(if (s.failed) "Keine Antwort" else "–")
    } else {
        add("Serverzeit: ${time(r.serverTimeMillis)}")
        add("Abweichung der Gerätezeit: ${r.offsetMillis} ms")
        add("Round-Trip: ${r.roundTripMillis} ms")
    }
}

internal fun lanThroughputReportLines(s: LanThroughputUiState): List<String> = buildList {
    add("Rolle: ${s.role}, Richtung: ${s.mode}")
    add("Eigene Adresse: ${s.ownAddress ?: "–"}, Port ${s.port}")
    if (s.host.isNotBlank()) add("Gegenstelle: ${s.host}")
    s.connectedClient?.let { add("Verbundener Client: $it") }
    s.latestSample?.let {
        add("Übertragen: ${it.bytesTransferred / 1_048_576} MiB in ${it.elapsedMs / 1000.0} s")
        add("Durchschnitt: ${"%.1f".format(Locale.GERMANY, it.averageMbps)} Mbit/s")
    }
    s.error?.let { add("Fehler: $it") }
}

internal fun interfacesReportLines(s: NetworkInterfacesUiState): List<String> = s.interfaces.flatMap { i ->
    listOf("${i.name} (${i.displayName}) – ${if (i.isUp) "aktiv" else "inaktiv"}${if (i.isLoopback) ", Loopback" else ""}, MTU ${i.mtu}") +
        i.addresses.map { "  $it" }
}

internal fun networkConfigReportLines(s: NetworkConfigUiState): List<String> {
    val i = s.info ?: return listOf("Kein aktives Netzwerk")
    return listOfNotNull(
        "Schnittstelle: ${i.interfaceName ?: "–"} (${if (i.isWifi) "WLAN" else "kein WLAN"})",
        "Adressen: ${i.ipAddresses.joinToString()}",
        "Gateway: ${i.gateway ?: "–"}",
        "DNS-Server: ${i.dnsServers.joinToString()}",
        i.searchDomains?.let { "Suchdomänen: $it" },
        "Privates DNS: ${if (i.privateDnsActive) "aktiv (${i.privateDnsServerName ?: "automatisch"})" else "aus"}",
        i.dhcpServer?.let { "DHCP-Server: $it" },
        i.dhcpLeaseSeconds?.let { "DHCP-Lease: $it s" },
    )
}

internal fun wifiReportLines(s: WifiInfoUiState): List<String> = buildList {
    s.connectionInfo?.let { c ->
        add("Verbunden: ${c.ssid ?: "?"} (${c.bssid ?: "?"})")
        add("Signal: ${c.rssiDbm ?: "?"} dBm, ${c.frequencyMhz ?: "?"} MHz, ${c.linkSpeedMbps ?: "?"} Mbit/s, IP ${c.ipAddress ?: "?"}")
        add("")
    }
    add("Sichtbare Netze (${s.networks.size}):")
    s.networks.forEach { n ->
        add("  %-32s %4d dBm  %5d MHz  %3d MHz  %s".format(n.ssid ?: "(versteckt)", n.rssiDbm, n.frequencyMhz, n.channelWidthMhz, if (n.isSecured) "verschlüsselt" else "OFFEN"))
    }
}

internal fun subnetReportLines(s: SubnetUiState): List<String> = if (s.isIpv6) {
    val r = s.ipv6Result
    listOf("Eingabe: ${s.ip}/${s.ipv6Prefix}") + (r?.let {
        listOf("Netz: ${it.networkAddress}", "Erste Adresse: ${it.firstAddress}", "Letzte Adresse: ${it.lastAddress}", "Adressen: ${it.totalAddresses}")
    } ?: listOf("ungültige Eingabe"))
} else {
    val r = s.result
    listOf("Eingabe: ${s.ip}/${s.prefixText}") + (r?.let {
        listOf(
            "Netz: ${it.networkAddress}", "Maske: ${it.subnetMask}", "Wildcard: ${it.wildcardMask}",
            "Broadcast: ${it.broadcastAddress}", "Hosts: ${it.firstUsableHost ?: "–"} – ${it.lastUsableHost ?: "–"} (${it.usableHostCount})",
        )
    } ?: listOf("ungültige Eingabe"))
}

internal fun vlsmReportLines(s: VlsmUiState): List<String> = buildList {
    add("Basisnetz: ${s.baseIp}/${s.basePrefixText}, Bedarf: ${s.requirementsText}")
    add("")
    s.allocations?.forEach { a ->
        add("%-10s %s/%d  %s – %s  (%d Hosts)".format(a.label, a.networkAddress, a.prefixLength, a.firstUsableHost ?: "–", a.lastUsableHost ?: "–", a.usableHostCount))
    }
    s.error?.let { add("Fehler: $it") }
}
