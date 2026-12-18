package de.ble1st.netzwerkzeug.audit

import de.ble1st.netzwerkzeug.audit.checks.DnsAuditCheck
import de.ble1st.netzwerkzeug.audit.checks.HttpAuditCheck
import de.ble1st.netzwerkzeug.audit.checks.PortServiceCheck
import de.ble1st.netzwerkzeug.audit.checks.SshAuditCheck
import de.ble1st.netzwerkzeug.audit.checks.TlsAuditCheck
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import java.net.InetAddress

/**
 * Führt einen Sicherheits-Check aus: Ports & Dienste, TLS auf den offenen TLS-Ports, HTTP-Header
 * auf den Web-Ports, die SSH-Identifikation und die DNS-Einträge der Domain. Jede Prüfung ist
 * rein lesend und öffnet nur wenige Verbindungen. Ohne [Authorization] passend zum Ziel startet
 * nichts.
 */
class AuditEngine(
    private val portCheck: PortServiceCheck,
    private val tlsCheck: TlsAuditCheck,
    private val httpCheck: HttpAuditCheck,
    private val sshCheck: SshAuditCheck,
    private val dnsCheck: DnsAuditCheck,
) {
    fun run(
        input: String,
        checks: Set<AuditCheck>,
        ports: List<Int>,
        authorization: Authorization,
    ): Flow<AuditEvent> = channelFlow {
        val (host, isIp) = AuditTarget.parse(input)
        require(authorization.target.equals(host, ignoreCase = true)) { "Erlaubnis gilt für ein anderes Ziel" }
        require(authorization.basis.isNotBlank()) { "Grundlage der Erlaubnis fehlt" }
        TLog.i(TAG, "Sicherheits-Check START ziel=$host checks=$checks ports=${ports.size} erlaubnis=\"${authorization.basis}\" bestätigt=${authorization.confirmedAtMillis}")

        val started = System.currentTimeMillis()
        val findings = mutableListOf<Finding>()
        var openPorts = emptyList<OpenPort>()
        var cancelled = false

        val address = withContext(Dispatchers.IO) { InetAddress.getByName(host) }
        val target = AuditTarget(input, if (isIp) null else host, address)
        TLog.i(TAG, "Ziel aufgelöst: $host → ${target.ip}, privat=${target.isPrivate}")

        suspend fun addAll(list: List<Finding>) {
            list.forEach { findings += it; send(AuditEvent.FindingAdded(it)) }
        }

        try {
            if (checks.any { it in PORT_BASED_CHECKS }) {
                send(AuditEvent.Phase(AuditCheck.PORTS, "Prüfe ${ports.size} Ports auf ${target.ip} …"))
                openPorts = portCheck.scan(target, ports) { done, total ->
                    if (done % 8 == 0 || done == total) trySend(AuditEvent.Progress("Ports: $done / $total"))
                }
            }
            if (AuditCheck.PORTS in checks) {
                val portFindings = openPorts.mapNotNull { AuditPorts.assess(it.port, target.isPrivate) }.toMutableList()
                if (openPorts.isEmpty()) {
                    portFindings += Finding(AuditCheck.PORTS, Severity.INFO, "Keine offenen Ports gefunden",
                        "Keiner der ${ports.size} geprüften Ports hat eine TCP-Verbindung angenommen (zu oder gefiltert).")
                } else {
                    portFindings += Finding(AuditCheck.PORTS, Severity.INFO, "${openPorts.size} offene Ports",
                        openPorts.joinToString { "${it.port}/${it.service}" },
                        "Prüfen, ob jeder dieser Dienste wirklich erreichbar sein muss.")
                }
                addAll(portFindings)
            }
            if (AuditCheck.HTTP in checks) {
                val webPorts = openPorts.map { it.port }.filter { it in AuditPorts.WEB_PORTS }
                if (webPorts.isEmpty()) {
                    addAll(
                        listOf(
                            Finding(
                                AuditCheck.HTTP, Severity.INFO, "Kein Web-Port offen",
                                "Unter den offenen Ports ist keiner aus dem Web-Profil.",
                            ),
                        ),
                    )
                }
                for (port in webPorts) {
                    send(AuditEvent.Phase(AuditCheck.HTTP, "HTTP-Header auf Port $port …"))
                    addAll(httpCheck.check(target, port))
                }
            }
            if (AuditCheck.SSH in checks) {
                val sshPorts = openPorts.map { it.port }.filter { it in AuditPorts.SSH_PORTS }
                if (sshPorts.isEmpty()) {
                    addAll(
                        listOf(
                            Finding(
                                AuditCheck.SSH, Severity.INFO, "Kein SSH-Port offen",
                                "Unter den offenen Ports ist keiner aus dem SSH-Profil.",
                            ),
                        ),
                    )
                }
                for (port in sshPorts) {
                    send(AuditEvent.Phase(AuditCheck.SSH, "SSH-Kennung auf Port $port …"))
                    addAll(sshCheck.check(target, port))
                }
            }
            if (AuditCheck.DNS in checks) {
                send(AuditEvent.Phase(AuditCheck.DNS, "DNS-Einträge prüfen …"))
                addAll(dnsCheck.check(target))
            }
            if (AuditCheck.TLS in checks) {
                val tlsPorts = openPorts.map { it.port }.filter { it in AuditPorts.DIRECT_TLS_PORTS }
                if (tlsPorts.isEmpty()) {
                    addAll(listOf(Finding(AuditCheck.TLS, Severity.INFO, "Kein TLS-Port offen", "Unter den offenen Ports ist keiner mit direktem TLS.")))
                }
                for (port in tlsPorts) {
                    send(AuditEvent.Phase(AuditCheck.TLS, "TLS auf Port $port …"))
                    addAll(tlsCheck.check(target, port))
                }
            }
        } catch (e: CancellationException) {
            cancelled = true
            TLog.w(TAG, "Sicherheits-Check abgebrochen")
            throw e
        } finally {
            val report = AuditReport(
                target = host,
                resolvedAddress = target.ip,
                isPrivateTarget = target.isPrivate,
                checks = checks.sortedBy { it.ordinal },
                authorization = authorization,
                startedAtMillis = started,
                durationMs = System.currentTimeMillis() - started,
                openPorts = openPorts,
                findings = findings.sortedBy { it.severity.ordinal },
                cancelled = cancelled,
            )
            TLog.i(TAG, "Sicherheits-Check ENDE ziel=$host dauer=${report.durationMs} ms befunde=${findings.size} score=${report.score} note=${report.grade} abgebrochen=$cancelled")
            if (!cancelled) send(AuditEvent.Done(report))
        }
    }

    private companion object {
        const val TAG = "Audit"

        /** Prüfungen, die die Port-Übersicht als Grundlage brauchen. */
        val PORT_BASED_CHECKS = setOf(AuditCheck.PORTS, AuditCheck.TLS, AuditCheck.HTTP, AuditCheck.SSH)
    }
}
