package de.ble1st.netzwerkzeug.tools.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SavedTarget(val id: Long, val label: String, val target: String)

enum class SavedTargetTool { PING, PORT_SCAN, WAKE_ON_LAN }

/** One shared table (discriminated by [SavedTargetTool]) for every tool's "remember this
 * target" favorites — Ping/PortScan/WakeOnLan all share the exact same shape (a label + a target
 * string), so a single repository serves all three instead of one per tool. */
class SavedTargetsRepository constructor(
    private val dao: SavedTargetDao,
) {
    fun observeForTool(tool: SavedTargetTool): Flow<List<SavedTarget>> =
        dao.observeForTool(tool.name).map { entities -> entities.map { SavedTarget(it.id, it.label, it.target) } }

    suspend fun save(tool: SavedTargetTool, label: String, target: String) {
        dao.insert(
            SavedTargetEntity(
                toolType = tool.name,
                label = label,
                target = target,
                lastUsedAtMillis = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun touch(id: Long) = dao.touch(id, System.currentTimeMillis())

    suspend fun delete(id: Long) = dao.delete(id)
}
