package com.example.data

import android.content.Context
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumMapState
import com.example.model.SeatGroupInfo
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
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
import java.util.concurrent.atomic.AtomicLong

/**
 * Persistencia local inmediata del estado del Mapa de Sillas - Auditorio usando SharedPreferences.
 * Conserva todos los cambios al rotar pantalla, cambiar de pestaña o reiniciar la aplicación.
 */
class AuditoriumSeatStore(
    context: Context,
    loadImmediately: Boolean = true,
    private val persistAsync: Boolean = false
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val persistMutex = Mutex()
    private val persistVersion = AtomicLong(0L)

    @Volatile
    private var hasAuthoritativeUpdate = false

    private val initialState = if (loadImmediately) {
        AuditoriumConfig.deserializeStateFromJson(prefs.getString(KEY_SEAT_STATES, null))
    } else {
        AuditoriumMapState()
    }

    private val _seatStatuses = MutableStateFlow(initialState.seatStatuses)
    val seatStatuses: StateFlow<Map<String, SeatStatus>> = _seatStatuses.asStateFlow()

    private val _seatNames = MutableStateFlow(initialState.seatNames)
    val seatNames: StateFlow<Map<String, String>> = _seatNames.asStateFlow()

    private val _waitingGuests = MutableStateFlow(initialState.waitingGuests)
    val waitingGuests: StateFlow<List<WaitingGuest>> = _waitingGuests.asStateFlow()

    private val _seatGroups = MutableStateFlow(initialState.seatGroups)
    val seatGroups: StateFlow<Map<String, SeatGroupInfo>> = _seatGroups.asStateFlow()

    /**
     * Carga el estado inicial desde disco en un hilo de E/S sin bloquear el hilo principal.
     * No sobrescribe cambios si ya hubo una actualización local o remota más reciente.
     */
    suspend fun loadFromDisk() {
        if (hasAuthoritativeUpdate) return
        val loaded = withContext(Dispatchers.IO) {
            AuditoriumConfig.deserializeStateFromJson(prefs.getString(KEY_SEAT_STATES, null))
        }
        if (!hasAuthoritativeUpdate &&
            _seatStatuses.value.isEmpty() &&
            _seatNames.value.isEmpty() &&
            _waitingGuests.value.isEmpty() &&
            _seatGroups.value.isEmpty()
        ) {
            _seatStatuses.value = loaded.seatStatuses
            _seatNames.value = loaded.seatNames
            _waitingGuests.value = loaded.waitingGuests
            _seatGroups.value = loaded.seatGroups
        }
    }

    fun setSeatStatus(seatId: String, status: SeatStatus, friendName: String? = null) {
        val prevStatus = _seatStatuses.value[seatId] ?: SeatStatus.AVAILABLE
        val nextStatuses = AuditoriumConfig.setSeatStatus(_seatStatuses.value, seatId, status)
        val nextNames = _seatNames.value.toMutableMap()
        val nextGroups = _seatGroups.value.toMutableMap()
        if (status.supportsGuestName) {
            if (friendName != null) {
                val clean = AuditoriumConfig.sanitizeFriendName(friendName)
                if (clean != null) {
                    val existingName = _seatNames.value[seatId]
                    nextNames[seatId] = clean
                    if (prevStatus != status || existingName != clean) {
                        nextGroups.remove(seatId)
                    }
                } else {
                    nextNames.remove(seatId)
                    nextGroups.remove(seatId)
                }
            } else if (prevStatus != status) {
                nextNames.remove(seatId)
                nextGroups.remove(seatId)
            }
        } else {
            nextNames.remove(seatId)
            nextGroups.remove(seatId)
        }
        updateAndPersist(nextStatuses, nextNames, _waitingGuests.value, nextGroups)
    }

    fun setSeatStatusWithGroup(
        seatId: String,
        status: SeatStatus,
        guestName: String?,
        groupInfo: SeatGroupInfo?
    ) {
        val nextStatuses = AuditoriumConfig.setSeatStatus(_seatStatuses.value, seatId, status)
        val nextNames = _seatNames.value.toMutableMap()
        val nextGroups = _seatGroups.value.toMutableMap()
        if (status.supportsGuestName) {
            val cleanName = AuditoriumConfig.sanitizeFriendName(guestName)
            if (cleanName != null) {
                nextNames[seatId] = cleanName
                val gid = groupInfo?.groupId?.trim().orEmpty()
                if (gid.isNotBlank()) {
                    nextGroups[seatId] = SeatGroupInfo(
                        groupId = gid.take(24),
                        groupLabel = AuditoriumConfig.sanitizeFriendName(groupInfo?.groupLabel)
                    )
                } else {
                    nextGroups.remove(seatId)
                }
            } else {
                nextNames.remove(seatId)
                nextGroups.remove(seatId)
            }
        } else {
            nextNames.remove(seatId)
            nextGroups.remove(seatId)
        }
        updateAndPersist(nextStatuses, nextNames, _waitingGuests.value, nextGroups)
    }

    fun setFriendName(seatId: String, friendName: String?) {
        setSeatStatus(seatId, SeatStatus.FRIENDS, friendName)
    }

    fun setGuestName(seatId: String, status: SeatStatus, guestName: String?) {
        setSeatStatus(seatId, status, guestName)
    }

    fun addWaitingGuest(name: String, status: SeatStatus): WaitingGuest? {
        val (nextQueue, added) = AuditoriumConfig.addWaitingGuest(_waitingGuests.value, name, status)
        if (added != null) {
            updateAndPersist(_seatStatuses.value, _seatNames.value, nextQueue, _seatGroups.value)
        }
        return added
    }

    fun addWaitingGroup(
        names: List<String>,
        status: SeatStatus,
        groupLabel: String? = null
    ): List<WaitingGuest> {
        val (nextQueue, added) = AuditoriumConfig.addWaitingGroup(_waitingGuests.value, names, status, groupLabel)
        if (added.isNotEmpty()) {
            updateAndPersist(_seatStatuses.value, _seatNames.value, nextQueue, _seatGroups.value)
        }
        return added
    }

    fun removeWaitingGuest(guestId: String) {
        val nextQueue = AuditoriumConfig.removeWaitingGuest(_waitingGuests.value, guestId)
        if (nextQueue.size != _waitingGuests.value.size) {
            updateAndPersist(_seatStatuses.value, _seatNames.value, nextQueue, _seatGroups.value)
        }
    }

    fun assignWaitingGuestToSeat(guestId: String, seatId: String): WaitingGuest? {
        val guest = _waitingGuests.value.firstOrNull { it.id == guestId } ?: return null
        val nextStatuses = AuditoriumConfig.setSeatStatus(_seatStatuses.value, seatId, guest.status)
        val nextNames = _seatNames.value.toMutableMap().apply {
            put(seatId, guest.name)
        }
        val nextGroups = _seatGroups.value.toMutableMap().apply {
            val gid = guest.groupId?.takeIf { it.isNotBlank() }
            if (gid != null) {
                put(seatId, SeatGroupInfo(groupId = gid, groupLabel = guest.groupLabel))
            } else {
                remove(seatId)
            }
        }
        val nextQueue = AuditoriumConfig.removeWaitingGuest(_waitingGuests.value, guestId)
        updateAndPersist(nextStatuses, nextNames, nextQueue, nextGroups)
        return guest
    }

    fun assignWaitingGroupToSeats(guestIds: List<String>, seatIds: List<String>): Int {
        if (guestIds.isEmpty() || seatIds.size < guestIds.size) return 0
        val currentQueue = _waitingGuests.value
        val byId = currentQueue.associateBy { it.id }
        val guests = guestIds.mapNotNull { byId[it] }
        if (guests.isEmpty()) return 0

        var nextStatuses = _seatStatuses.value
        val nextNames = _seatNames.value.toMutableMap()
        val nextGroups = _seatGroups.value.toMutableMap()
        val assignedIds = mutableSetOf<String>()
        guests.forEachIndexed { idx, guest ->
            val seatId = seatIds.getOrNull(idx) ?: return@forEachIndexed
            nextStatuses = AuditoriumConfig.setSeatStatus(nextStatuses, seatId, guest.status)
            nextNames[seatId] = guest.name
            val gid = guest.groupId?.takeIf { it.isNotBlank() }
            if (gid != null) {
                nextGroups[seatId] = SeatGroupInfo(groupId = gid, groupLabel = guest.groupLabel)
            } else {
                nextGroups.remove(seatId)
            }
            assignedIds.add(guest.id)
        }
        val nextQueue = currentQueue.filterNot { it.id in assignedIds }
        updateAndPersist(nextStatuses, nextNames, nextQueue, nextGroups)
        return assignedIds.size
    }

    fun cycleSeat(seatId: String) {
        val previous = _seatStatuses.value
        val nextStatuses = AuditoriumConfig.cycleSeat(previous, seatId)
        val nextNames = AuditoriumConfig.pruneNamesOnStatusChange(previous, nextStatuses, _seatNames.value)
        val nextGroups = AuditoriumConfig.pruneGroupsOnStatusChange(previous, nextStatuses, nextNames, _seatGroups.value)
        updateAndPersist(nextStatuses, nextNames, _waitingGuests.value, nextGroups)
    }

    fun setRowStatus(rowLabel: String, status: SeatStatus) {
        val previous = _seatStatuses.value
        val nextStatuses = AuditoriumConfig.setRowStatus(previous, rowLabel, status)
        val nextNames = AuditoriumConfig.pruneNamesOnStatusChange(previous, nextStatuses, _seatNames.value)
        val nextGroups = AuditoriumConfig.pruneGroupsOnStatusChange(previous, nextStatuses, nextNames, _seatGroups.value)
        updateAndPersist(nextStatuses, nextNames, _waitingGuests.value, nextGroups)
    }

    fun cycleRow(rowLabel: String) {
        val previous = _seatStatuses.value
        val nextStatuses = AuditoriumConfig.cycleRowStatus(previous, rowLabel)
        val nextNames = AuditoriumConfig.pruneNamesOnStatusChange(previous, nextStatuses, _seatNames.value)
        val nextGroups = AuditoriumConfig.pruneGroupsOnStatusChange(previous, nextStatuses, nextNames, _seatGroups.value)
        updateAndPersist(nextStatuses, nextNames, _waitingGuests.value, nextGroups)
    }

    fun resetAll(clearWaitingQueue: Boolean = true) {
        val nextQueue = if (clearWaitingQueue) emptyList() else _waitingGuests.value
        updateAndPersist(emptyMap(), emptyMap(), nextQueue, emptyMap())
    }

    fun replaceAll(
        nextStatuses: Map<String, SeatStatus>,
        nextNames: Map<String, String> = emptyMap(),
        nextQueue: List<WaitingGuest> = emptyList(),
        nextGroups: Map<String, SeatGroupInfo> = emptyMap()
    ) {
        val prunedNames = AuditoriumConfig.pruneNames(nextStatuses, nextNames)
        val prunedGroups = AuditoriumConfig.pruneGroups(nextStatuses, prunedNames, nextGroups)
        if (nextStatuses == _seatStatuses.value &&
            prunedNames == _seatNames.value &&
            nextQueue == _waitingGuests.value &&
            prunedGroups == _seatGroups.value
        ) {
            hasAuthoritativeUpdate = true
            return
        }
        updateAndPersist(nextStatuses, prunedNames, nextQueue, prunedGroups)
    }

    private fun updateAndPersist(
        nextStatuses: Map<String, SeatStatus>,
        nextNames: Map<String, String>,
        nextQueue: List<WaitingGuest>,
        nextGroups: Map<String, SeatGroupInfo>
    ) {
        hasAuthoritativeUpdate = true
        val prunedNames = AuditoriumConfig.pruneNames(nextStatuses, nextNames)
        val prunedGroups = AuditoriumConfig.pruneGroups(nextStatuses, prunedNames, nextGroups)
        _seatStatuses.value = nextStatuses
        _seatNames.value = prunedNames
        _waitingGuests.value = nextQueue
        _seatGroups.value = prunedGroups
        if (persistAsync) {
            val version = persistVersion.incrementAndGet()
            val statusesCopy = nextStatuses.toMap()
            val namesCopy = prunedNames.toMap()
            val queueCopy = nextQueue.toList()
            val groupsCopy = prunedGroups.toMap()
            persistScope.launch {
                persistMutex.withLock {
                    if (version == persistVersion.get()) {
                        val serialized = AuditoriumConfig.serializeStateToJson(statusesCopy, namesCopy, queueCopy, groupsCopy)
                        prefs.edit().putString(KEY_SEAT_STATES, serialized).apply()
                    }
                }
            }
        } else {
            val serialized = AuditoriumConfig.serializeStateToJson(nextStatuses, prunedNames, nextQueue, prunedGroups)
            prefs.edit().putString(KEY_SEAT_STATES, serialized).apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "capes_juda_auditorium_seats"
        private const val KEY_SEAT_STATES = "seat_statuses_json_v1"
    }
}
