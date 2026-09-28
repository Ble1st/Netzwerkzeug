package de.ble1st.netzwerkzeug.audit

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import de.ble1st.netzwerkzeug.log.TLog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

/** Ein gespeicherter Bericht; der komplette [AuditReport] liegt als JSON in [reportJson]. */
@Entity(tableName = "audit_runs")
data class AuditRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val target: String,
    val startedAtMillis: Long,
    val score: Int,
    val grade: String,
    val reportJson: String,
)

@Dao
interface AuditDao {
    @Query("SELECT * FROM audit_runs ORDER BY startedAtMillis DESC")
    fun observeAll(): Flow<List<AuditRunEntity>>

    @Insert
    suspend fun insert(run: AuditRunEntity): Long

    @Query("DELETE FROM audit_runs WHERE id = :id")
    suspend fun delete(id: Long)
}

data class SavedAudit(val id: Long, val report: AuditReport)

class AuditRepository(private val dao: AuditDao) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observe(): Flow<List<SavedAudit>> = dao.observeAll().map { rows ->
        rows.mapNotNull { row ->
            runCatching { SavedAudit(row.id, json.decodeFromString(AuditReport.serializer(), row.reportJson)) }
                .onFailure { TLog.w(TAG, "Bericht ${row.id} nicht lesbar", it) }
                .getOrNull()
        }
    }

    suspend fun save(report: AuditReport): Long =
        dao.insert(
            AuditRunEntity(
                target = report.target,
                startedAtMillis = report.startedAtMillis,
                score = report.score,
                grade = report.grade,
                reportJson = json.encodeToString(AuditReport.serializer(), report),
            ),
        ).also { TLog.i(TAG, "Bericht gespeichert id=$it ziel=${report.target}") }

    suspend fun delete(id: Long) {
        dao.delete(id)
        TLog.i(TAG, "Bericht gelöscht id=$id")
    }

    private companion object {
        const val TAG = "AuditRepo"
    }
}

/** Text-Zeilen für PDF-Export und Teilen. */
object AuditReportFormatter {
    fun lines(report: AuditReport): List<String> = buildList {
        val fmt = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.GERMANY)
        add("Ziel: ${report.target}${report.resolvedAddress?.let { " ($it)" } ?: ""} – ${if (report.isPrivateTarget) "lokales Netz" else "öffentlich"}")
        add("Zeitpunkt: ${fmt.format(java.util.Date(report.startedAtMillis))}, Dauer ${report.durationMs / 1000} s")
        add("Erlaubnis: ${report.authorization.basis} (bestätigt ${fmt.format(java.util.Date(report.authorization.confirmedAtMillis))})")
        add("Prüfbereiche: ${report.checks.joinToString { it.label }}")
        add("Ergebnis: Note ${report.grade}, ${report.score}/100 Punkte")
        add("")
        add("Offene Ports: ${report.openPorts.ifEmpty { null }?.joinToString { "${it.port}/${it.service}" } ?: "keine"}")
        report.openPorts.filter { it.banner != null }.forEach { add("  Banner ${it.port}: ${it.banner}") }
        add("")
        report.findings.forEach { f ->
            add("[${f.severity.label}] ${f.check.label}: ${f.title}")
            add("  ${f.detail}")
            f.recommendation?.let { add("  Empfehlung: $it") }
        }
        add("")
        add("Hinweis: Automatische Prüfung ohne Gewähr, ersetzt kein professionelles Audit.")
    }
}
