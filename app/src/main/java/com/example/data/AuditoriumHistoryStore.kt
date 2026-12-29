package com.example.data

import android.content.Context
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumServiceSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Almacena el historial local de cultos/eventos del Mapa de Sillas - Auditorio
 * para comparar asistencia y conservar listas antes de reiniciar el mapa.
 */
class AuditoriumHistoryStore(
    context: Context,
    loadImmediately: Boolean = true,
    private val persistAsync: Boolean = false
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()

    private val _snapshots = MutableStateFlow(
        if (loadImmediately) {
            AuditoriumConfig.deserializeSnapshotsFromJson(prefs.getString(KEY_SNAPSHOTS, null))
        } else {
            emptyList()
        }
    )
    val snapshots: StateFlow<List<AuditoriumServiceSnapshot>> = _snapshots.asStateFlow()

    suspend fun loadFromDisk() {
        val loaded = withContext(Dispatchers.IO) {
            AuditoriumConfig.deserializeSnapshotsFromJson(prefs.getString(KEY_SNAPSHOTS, null))
        }
        if (_snapshots.value.isEmpty() && loaded.isNotEmpty()) {
            _snapshots.value = loaded
        }
    }

    fun saveSnapshot(snapshot: AuditoriumServiceSnapshot) {
        val next = (listOf(snapshot) + _snapshots.value.filterNot { it.id == snapshot.id }).take(MAX_SNAPSHOTS)
        _snapshots.value = next
        persist(next)
    }

    fun deleteSnapshot(snapshotId: String) {
        val next = _snapshots.value.filterNot { it.id == snapshotId }
        _snapshots.value = next
        persist(next)
    }

    private fun persist(list: List<AuditoriumServiceSnapshot>) {
        if (persistAsync) {
            val copy = list.toList()
            scope.launch {
                mutex.withLock {
                    prefs.edit()
                        .putString(KEY_SNAPSHOTS, AuditoriumConfig.serializeSnapshotsToJson(copy))
                        .apply()
                }
            }
        } else {
            prefs.edit()
                .putString(KEY_SNAPSHOTS, AuditoriumConfig.serializeSnapshotsToJson(list))
                .apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "capes_juda_auditorium_history"
        private const val KEY_SNAPSHOTS = "service_snapshots_json_v1"
        private const val MAX_SNAPSHOTS = 25
    }
}
