package com.example.data

import android.content.Context
import com.example.model.AuditoriumConfig
import com.example.model.SeatStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persistencia local inmediata del estado del Mapa de Sillas - Auditorio usando SharedPreferences.
 * Conserva todos los cambios al rotar pantalla, cambiar de pestaña o reiniciar la aplicación.
 */
class AuditoriumSeatStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val initialState = AuditoriumConfig.deserializeStateFromJson(prefs.getString(KEY_SEAT_STATES, null))

    private val _seatStatuses = MutableStateFlow(initialState.seatStatuses)
    val seatStatuses: StateFlow<Map<String, SeatStatus>> = _seatStatuses.asStateFlow()

    private val _seatNames = MutableStateFlow(initialState.seatNames)
    val seatNames: StateFlow<Map<String, String>> = _seatNames.asStateFlow()

    fun setSeatStatus(seatId: String, status: SeatStatus, friendName: String? = null) {
        val prevStatus = _seatStatuses.value[seatId] ?: SeatStatus.AVAILABLE
        val nextStatuses = AuditoriumConfig.setSeatStatus(_seatStatuses.value, seatId, status)
        val nextNames = _seatNames.value.toMutableMap()
        if (status.supportsGuestName) {
            if (friendName != null) {
                val clean = AuditoriumConfig.sanitizeFriendName(friendName)
                if (clean != null) {
                    nextNames[seatId] = clean
                } else {
                    nextNames.remove(seatId)
                }
            } else if (prevStatus != status) {
                nextNames.remove(seatId)
            }
        } else {
            nextNames.remove(seatId)
        }
        updateAndPersist(nextStatuses, nextNames)
    }

    fun setFriendName(seatId: String, friendName: String?) {
        setSeatStatus(seatId, SeatStatus.FRIENDS, friendName)
    }

    fun setGuestName(seatId: String, status: SeatStatus, guestName: String?) {
        setSeatStatus(seatId, status, guestName)
    }

    fun cycleSeat(seatId: String) {
        val previous = _seatStatuses.value
        val nextStatuses = AuditoriumConfig.cycleSeat(previous, seatId)
        val nextNames = AuditoriumConfig.pruneNamesOnStatusChange(previous, nextStatuses, _seatNames.value)
        updateAndPersist(nextStatuses, nextNames)
    }

    fun setRowStatus(rowLabel: String, status: SeatStatus) {
        val previous = _seatStatuses.value
        val nextStatuses = AuditoriumConfig.setRowStatus(previous, rowLabel, status)
        val nextNames = AuditoriumConfig.pruneNamesOnStatusChange(previous, nextStatuses, _seatNames.value)
        updateAndPersist(nextStatuses, nextNames)
    }

    fun cycleRow(rowLabel: String) {
        val previous = _seatStatuses.value
        val nextStatuses = AuditoriumConfig.cycleRowStatus(previous, rowLabel)
        val nextNames = AuditoriumConfig.pruneNamesOnStatusChange(previous, nextStatuses, _seatNames.value)
        updateAndPersist(nextStatuses, nextNames)
    }

    fun resetAll() {
        updateAndPersist(emptyMap(), emptyMap())
    }

    fun replaceAll(nextStatuses: Map<String, SeatStatus>, nextNames: Map<String, String> = emptyMap()) {
        updateAndPersist(nextStatuses, AuditoriumConfig.pruneNames(nextStatuses, nextNames))
    }

    private fun updateAndPersist(nextStatuses: Map<String, SeatStatus>, nextNames: Map<String, String>) {
        val prunedNames = AuditoriumConfig.pruneNames(nextStatuses, nextNames)
        _seatStatuses.value = nextStatuses
        _seatNames.value = prunedNames
        val serialized = AuditoriumConfig.serializeStateToJson(nextStatuses, prunedNames)
        prefs.edit().putString(KEY_SEAT_STATES, serialized).apply()
    }

    companion object {
        private const val PREFS_NAME = "capes_juda_auditorium_seats"
        private const val KEY_SEAT_STATES = "seat_statuses_json_v1"
    }
}
