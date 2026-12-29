package com.example.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Estados posibles de una silla/butaca en el Auditorio.
 * Ciclo al tocar: AVAILABLE (Disponible) -> OCCUPIED (Ocupada) -> FRIENDS (Amigos) -> VISIT (Visita) -> AVAILABLE.
 */
enum class SeatStatus(
    val code: String,
    val labelEs: String,
    val shortLabelEs: String
) {
    AVAILABLE(
        code = "AVAILABLE",
        labelEs = "Disponible",
        shortLabelEs = "Libre"
    ),
    OCCUPIED(
        code = "OCCUPIED",
        labelEs = "Ocupada",
        shortLabelEs = "Ocupada"
    ),
    FRIENDS(
        code = "FRIENDS",
        labelEs = "Amigos",
        shortLabelEs = "Amigos"
    ),
    VISIT(
        code = "VISIT",
        labelEs = "Visita",
        shortLabelEs = "Visita"
    );

    val supportsGuestName: Boolean
        get() = this == OCCUPIED || this == FRIENDS || this == VISIT

    val supportsDoorQueue: Boolean
        get() = this == FRIENDS || this == VISIT

    fun next(): SeatStatus = when (this) {
        AVAILABLE -> OCCUPIED
        OCCUPIED -> FRIENDS
        FRIENDS -> VISIT
        VISIT -> AVAILABLE
    }

    companion object {
        fun fromCode(code: String?): SeatStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: AVAILABLE
    }
}

enum class AuditoriumSide(val code: String, val labelEs: String) {
    A("A", "Lado A"),
    B("B", "Lado B")
}

data class AuditoriumSeat(
    val id: String,
    val side: AuditoriumSide,
    val rowLabel: String,
    val seatNumber: Int,
    val status: SeatStatus = SeatStatus.AVAILABLE,
    val friendName: String? = null
)

data class WaitingGuest(
    val id: String,
    val name: String,
    val status: SeatStatus,
    val createdAtMillis: Long = 0L,
    val groupId: String? = null,
    val groupLabel: String? = null
)

data class AuditoriumSearchResult(
    val query: String = "",
    val matchingSeatIds: Set<String> = emptySet(),
    val matchingAssigned: List<NamedFriendSeat> = emptyList(),
    val matchingWaiting: List<WaitingGuest> = emptyList()
) {
    val totalMatches: Int get() = matchingAssigned.size + matchingWaiting.size
}

data class AuditoriumServiceSnapshot(
    val id: String,
    val title: String,
    val savedAtMillis: Long,
    val summary: AuditoriumSummary,
    val namedGuests: List<NamedFriendSeat> = emptyList(),
    val unassignedGuests: List<WaitingGuest> = emptyList()
)

data class SeatGroupInfo(
    val groupId: String,
    val groupLabel: String? = null
)

data class GuestGroupCluster(
    val groupId: String,
    val label: String,
    val assignedGuests: List<NamedFriendSeat>,
    val waitingGuests: List<WaitingGuest>
) {
    val totalMembers: Int get() = assignedGuests.size + waitingGuests.size
}

data class GroupedGuestsPartition(
    val groups: List<GuestGroupCluster>,
    val individualAssigned: List<NamedFriendSeat>,
    val individualWaiting: List<WaitingGuest>
)

data class AuditoriumMapState(
    val seatStatuses: Map<String, SeatStatus> = emptyMap(),
    val seatNames: Map<String, String> = emptyMap(),
    val waitingGuests: List<WaitingGuest> = emptyList(),
    val seatGroups: Map<String, SeatGroupInfo> = emptyMap()
)

data class NamedFriendSeat(
    val seatId: String,
    val rowLabel: String,
    val seatNumber: Int,
    val side: AuditoriumSide,
    val name: String,
    val status: SeatStatus = SeatStatus.FRIENDS,
    val groupId: String? = null,
    val groupLabel: String? = null
)

data class AuditoriumRow(
    val label: String,
    val side: AuditoriumSide,
    val seats: List<AuditoriumSeat>
) {
    val availableCount: Int get() = seats.count { it.status == SeatStatus.AVAILABLE }
    val occupiedCount: Int get() = seats.count { it.status == SeatStatus.OCCUPIED }
    val friendsCount: Int get() = seats.count { it.status == SeatStatus.FRIENDS }
    val visitsCount: Int get() = seats.count { it.status == SeatStatus.VISIT }

    val dominantStatus: SeatStatus
        get() = when {
            occupiedCount == seats.size -> SeatStatus.OCCUPIED
            friendsCount == seats.size -> SeatStatus.FRIENDS
            visitsCount == seats.size -> SeatStatus.VISIT
            availableCount == seats.size -> SeatStatus.AVAILABLE
            occupiedCount >= friendsCount && occupiedCount >= visitsCount && occupiedCount >= availableCount -> SeatStatus.OCCUPIED
            friendsCount >= visitsCount && friendsCount >= availableCount -> SeatStatus.FRIENDS
            visitsCount >= availableCount -> SeatStatus.VISIT
            else -> SeatStatus.AVAILABLE
        }
}

data class AuditoriumSummary(
    val total: Int = AuditoriumConfig.TOTAL_SEATS,
    val available: Int = AuditoriumConfig.TOTAL_SEATS,
    val occupied: Int = 0,
    val reservedFriends: Int = 0,
    val visits: Int = 0
)

/**
 * Configuración exacta del auditorio de CAPES JUDA:
 * - Lado A: A1 a A15 (15 filas x 10 sillas = 150 sillas)
 * - Lado B: B1 a B12 (12 filas x 10 sillas = 120 sillas)
 * Total: 270 sillas.
 */
object AuditoriumConfig {
    const val SEATS_PER_ROW = 10

    val SIDE_A_ROWS: List<String> = (1..15).map { "A$it" }

    val SIDE_B_ROWS: List<String> = (1..12).map { "B$it" }

    val SIDE_A_SEATS: Int = SIDE_A_ROWS.size * SEATS_PER_ROW
    val SIDE_B_SEATS: Int = SIDE_B_ROWS.size * SEATS_PER_ROW
    val TOTAL_SEATS: Int = SIDE_A_SEATS + SIDE_B_SEATS

    const val MAX_FRIEND_NAME_LENGTH = 40
    const val MAX_WAITING_GUESTS = 80
    private const val JSON_NAMES_KEY = "_names"
    private const val JSON_QUEUE_KEY = "_queue"
    private const val JSON_GROUPS_KEY = "_groups"

    fun seatId(rowLabel: String, seatNumber: Int): String = "${rowLabel}_$seatNumber"

    fun addWaitingGuest(
        queue: List<WaitingGuest>,
        rawName: String?,
        status: SeatStatus,
        nowMillis: Long = System.currentTimeMillis(),
        groupId: String? = null,
        groupLabel: String? = null
    ): Pair<List<WaitingGuest>, WaitingGuest?> {
        if (!status.supportsDoorQueue || queue.size >= MAX_WAITING_GUESTS) return queue to null
        val cleanName = sanitizeFriendName(rawName) ?: return queue to null
        val cleanGroupLabel = sanitizeFriendName(groupLabel)
        val newGuest = WaitingGuest(
            id = "wg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            name = cleanName,
            status = status,
            createdAtMillis = nowMillis,
            groupId = groupId?.takeIf { it.isNotBlank() },
            groupLabel = cleanGroupLabel
        )
        return (queue + newGuest) to newGuest
    }

    fun parseGroupNames(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(',', ';', '\n')
            .mapNotNull { sanitizeFriendName(it) }
            .distinctBy { normalizeSearchText(it) }
    }

    fun addWaitingGroup(
        queue: List<WaitingGuest>,
        names: List<String>,
        status: SeatStatus,
        groupLabel: String? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<List<WaitingGuest>, List<WaitingGuest>> {
        if (!status.supportsDoorQueue) return queue to emptyList()
        val remaining = (MAX_WAITING_GUESTS - queue.size).coerceAtLeast(0)
        val validNames = names.mapNotNull { sanitizeFriendName(it) }.take(remaining)
        if (validNames.isEmpty()) return queue to emptyList()
        val sharedGroupId = if (validNames.size >= 2) {
            "grp_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        } else {
            null
        }
        val cleanLabel = sanitizeFriendName(groupLabel) ?: if (validNames.size >= 2) "Grupo (${validNames.size})" else null
        val added = validNames.mapIndexed { idx, cleanName ->
            WaitingGuest(
                id = "wg_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                name = cleanName,
                status = status,
                createdAtMillis = nowMillis + idx,
                groupId = sharedGroupId,
                groupLabel = if (sharedGroupId != null) cleanLabel else null
            )
        }
        return (queue + added) to added
    }

    /**
     * Busca [count] sillas contiguas disponibles en la misma fila comenzando desde [anchorSeatId],
     * o en cualquier ventana contigua dentro de esa misma fila.
     */
    fun findContiguousSeatsForGroup(
        statuses: Map<String, SeatStatus>,
        anchorSeatId: String,
        count: Int
    ): List<String>? {
        if (count <= 0 || count > SEATS_PER_ROW) return null
        val rowLabel = anchorSeatId.substringBefore('_')
        val anchorNum = anchorSeatId.substringAfter('_', "").toIntOrNull() ?: return null
        if (rowLabel !in SIDE_A_ROWS && rowLabel !in SIDE_B_ROWS) return null

        fun isAvailable(seatNumber: Int): Boolean =
            (statuses[seatId(rowLabel, seatNumber)] ?: SeatStatus.AVAILABLE) == SeatStatus.AVAILABLE

        // 1. Prefer starting at anchorSeatId going up (1..10)
        if (anchorNum + count - 1 <= SEATS_PER_ROW) {
            val candidate = (anchorNum until anchorNum + count).map { it }
            if (candidate.all(::isAvailable)) return candidate.map { seatId(rowLabel, it) }
        }
        // 2. Try starting at anchorSeatId going down
        if (anchorNum - count + 1 >= 1) {
            val candidate = (anchorNum - count + 1..anchorNum).map { it }
            if (candidate.all(::isAvailable)) return candidate.map { seatId(rowLabel, it) }
        }
        // 3. Fallback: nearest contiguous block inside the same row
        var best: List<Int>? = null
        var bestDist = Int.MAX_VALUE
        for (start in 1..SEATS_PER_ROW - count + 1) {
            val block = (start until start + count).toList()
            if (block.all(::isAvailable)) {
                val dist = kotlin.math.abs(start - anchorNum)
                if (dist < bestDist) {
                    bestDist = dist
                    best = block
                }
            }
        }
        return best?.map { seatId(rowLabel, it) }
    }

    fun normalizeSearchText(raw: String): String {
        val decomposed = java.text.Normalizer.normalize(raw.trim().lowercase(), java.text.Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    fun searchAuditorium(
        rawQuery: String,
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        waitingGuests: List<WaitingGuest>
    ): AuditoriumSearchResult {
        val q = normalizeSearchText(rawQuery)
        if (q.isBlank()) return AuditoriumSearchResult()
        val assigned = namedGuestsList(statuses, seatNames).filter { guest ->
            val seatLabel = "${guest.rowLabel}-${guest.seatNumber}"
            normalizeSearchText(guest.name).contains(q) || normalizeSearchText(seatLabel).contains(q)
        }
        val waiting = waitingGuests.filter { guest ->
            normalizeSearchText(guest.name).contains(q) ||
                (guest.groupLabel != null && normalizeSearchText(guest.groupLabel).contains(q))
        }
        return AuditoriumSearchResult(
            query = rawQuery.trim(),
            matchingSeatIds = assigned.map { it.seatId }.toSet(),
            matchingAssigned = assigned,
            matchingWaiting = waiting
        )
    }

    fun buildServiceSnapshot(
        title: String,
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        waitingGuests: List<WaitingGuest>,
        nowMillis: Long = System.currentTimeMillis()
    ): AuditoriumServiceSnapshot {
        val cleanTitle = title.trim().take(60).ifBlank { "Servicio" }
        return AuditoriumServiceSnapshot(
            id = "svc_${UUID.randomUUID().toString().replace("-", "").take(10)}",
            title = cleanTitle,
            savedAtMillis = nowMillis,
            summary = calculateSummary(statuses),
            namedGuests = namedGuestsList(statuses, seatNames),
            unassignedGuests = waitingGuests.toList()
        )
    }

    fun serializeSnapshotsToJson(snapshots: List<AuditoriumServiceSnapshot>): String {
        val arr = JSONArray()
        snapshots.take(25).forEach { snap ->
            val obj = JSONObject()
            obj.put("id", snap.id)
            obj.put("title", snap.title)
            obj.put("ts", snap.savedAtMillis)
            obj.put("total", snap.summary.total)
            obj.put("avail", snap.summary.available)
            obj.put("occ", snap.summary.occupied)
            obj.put("fri", snap.summary.reservedFriends)
            obj.put("vis", snap.summary.visits)
            val namedArr = JSONArray()
            snap.namedGuests.forEach { g ->
                namedArr.put(
                    JSONObject().apply {
                        put("sid", g.seatId)
                        put("row", g.rowLabel)
                        put("num", g.seatNumber)
                        put("side", g.side.code)
                        put("n", g.name)
                        put("t", if (g.status == SeatStatus.VISIT) "V" else "F")
                    }
                )
            }
            obj.put("named", namedArr)
            val waitArr = JSONArray()
            snap.unassignedGuests.forEach { w ->
                waitArr.put(
                    JSONObject().apply {
                        put("id", w.id)
                        put("n", w.name)
                        put("t", if (w.status == SeatStatus.VISIT) "V" else "F")
                        if (!w.groupLabel.isNullOrBlank()) put("gl", w.groupLabel)
                    }
                )
            }
            obj.put("wait", waitArr)
            arr.put(obj)
        }
        return arr.toString()
    }

    fun deserializeSnapshotsFromJson(raw: String?): List<AuditoriumServiceSnapshot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = mutableListOf<AuditoriumServiceSnapshot>()
            for (i in 0 until arr.length().coerceAtMost(25)) {
                val obj = arr.optJSONObject(i) ?: continue
                val named = mutableListOf<NamedFriendSeat>()
                val namedArr = obj.optJSONArray("named")
                if (namedArr != null) {
                    for (j in 0 until namedArr.length()) {
                        val g = namedArr.optJSONObject(j) ?: continue
                        val name = sanitizeFriendName(g.optString("n")) ?: continue
                        val row = g.optString("row")
                        val side = if (g.optString("side") == "B") AuditoriumSide.B else AuditoriumSide.A
                        val status = if (g.optString("t") == "V") SeatStatus.VISIT else SeatStatus.FRIENDS
                        named.add(
                            NamedFriendSeat(
                                seatId = g.optString("sid"),
                                rowLabel = row,
                                seatNumber = g.optInt("num"),
                                side = side,
                                name = name,
                                status = status
                            )
                        )
                    }
                }
                val waiting = mutableListOf<WaitingGuest>()
                val waitArr = obj.optJSONArray("wait")
                if (waitArr != null) {
                    for (j in 0 until waitArr.length()) {
                        val w = waitArr.optJSONObject(j) ?: continue
                        val name = sanitizeFriendName(w.optString("n")) ?: continue
                        val status = if (w.optString("t") == "V") SeatStatus.VISIT else SeatStatus.FRIENDS
                        waiting.add(
                            WaitingGuest(
                                id = w.optString("id"),
                                name = name,
                                status = status,
                                groupLabel = w.optString("gl").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
                list.add(
                    AuditoriumServiceSnapshot(
                        id = obj.optString("id"),
                        title = obj.optString("title", "Servicio"),
                        savedAtMillis = obj.optLong("ts", 0L),
                        summary = AuditoriumSummary(
                            total = obj.optInt("total", TOTAL_SEATS),
                            available = obj.optInt("avail", TOTAL_SEATS),
                            occupied = obj.optInt("occ", 0),
                            reservedFriends = obj.optInt("fri", 0),
                            visits = obj.optInt("vis", 0)
                        ),
                        namedGuests = named,
                        unassignedGuests = waiting
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    fun removeWaitingGuest(queue: List<WaitingGuest>, guestId: String): List<WaitingGuest> =
        queue.filterNot { it.id == guestId }

    fun sanitizeFriendName(raw: String?): String? =
        raw?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX_FRIEND_NAME_LENGTH)?.takeIf { it.isNotBlank() }

    fun shortFriendLabel(name: String, maxChars: Int = 7): String {
        val firstToken = name.trim().substringBefore(' ').ifBlank { name.trim() }
        return if (firstToken.length <= maxChars) firstToken else firstToken.take((maxChars - 1).coerceAtLeast(1)) + "."
    }

    fun namedGuestsList(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        filterStatus: SeatStatus? = null,
        seatGroups: Map<String, SeatGroupInfo> = emptyMap()
    ): List<NamedFriendSeat> {
        val result = mutableListOf<NamedFriendSeat>()
        val orderedRows = SIDE_A_ROWS.map { AuditoriumSide.A to it } + SIDE_B_ROWS.map { AuditoriumSide.B to it }
        for ((side, rowLabel) in orderedRows) {
            for (n in 1..SEATS_PER_ROW) {
                val id = seatId(rowLabel, n)
                val status = statuses[id]
                val matches = status != null && status.supportsGuestName && (filterStatus == null || status == filterStatus)
                if (matches) {
                    val name = sanitizeFriendName(seatNames[id])
                    if (name != null) {
                        val group = seatGroups[id]
                        result.add(
                            NamedFriendSeat(
                                seatId = id,
                                rowLabel = rowLabel,
                                seatNumber = n,
                                side = side,
                                name = name,
                                status = status,
                                groupId = group?.groupId?.takeIf { it.isNotBlank() },
                                groupLabel = group?.groupLabel?.takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
        }
        return result
    }

    fun namedFriendsList(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        seatGroups: Map<String, SeatGroupInfo> = emptyMap()
    ): List<NamedFriendSeat> = namedGuestsList(statuses, seatNames, SeatStatus.FRIENDS, seatGroups)

    fun namedVisitsList(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        seatGroups: Map<String, SeatGroupInfo> = emptyMap()
    ): List<NamedFriendSeat> = namedGuestsList(statuses, seatNames, SeatStatus.VISIT, seatGroups)

    /**
     * Separa invitados asignados y en espera en bloques por familia/grupo (mismo groupId)
     * e invitados individuales, preservando el orden de aparición.
     */
    fun partitionGuestsByGroup(
        assigned: List<NamedFriendSeat>,
        waiting: List<WaitingGuest>
    ): GroupedGuestsPartition {
        val assignedByGroup = LinkedHashMap<String, MutableList<NamedFriendSeat>>()
        val waitingByGroup = LinkedHashMap<String, MutableList<WaitingGuest>>()
        val groupLabels = LinkedHashMap<String, String>()
        val orderedGroupIds = LinkedHashSet<String>()

        assigned.forEach { guest ->
            val gid = guest.groupId?.takeIf { it.isNotBlank() }
            if (gid != null) {
                orderedGroupIds.add(gid)
                assignedByGroup.getOrPut(gid) { mutableListOf() }.add(guest)
                guest.groupLabel?.takeIf { it.isNotBlank() }?.let { groupLabels.putIfAbsent(gid, it) }
            }
        }
        waiting.forEach { guest ->
            val gid = guest.groupId?.takeIf { it.isNotBlank() }
            if (gid != null) {
                orderedGroupIds.add(gid)
                waitingByGroup.getOrPut(gid) { mutableListOf() }.add(guest)
                guest.groupLabel?.takeIf { it.isNotBlank() }?.let { groupLabels.putIfAbsent(gid, it) }
            }
        }

        val activeGroupIds = orderedGroupIds.filter { gid ->
            val total = (assignedByGroup[gid]?.size ?: 0) + (waitingByGroup[gid]?.size ?: 0)
            total >= 2 || groupLabels.containsKey(gid)
        }.toSet()

        val groups = activeGroupIds.map { gid ->
            val aList = assignedByGroup[gid].orEmpty()
            val wList = waitingByGroup[gid].orEmpty()
            val rawLabel = groupLabels[gid]
            val label = rawLabel?.takeIf { it.isNotBlank() } ?: "Familia / Grupo"
            GuestGroupCluster(
                groupId = gid,
                label = label,
                assignedGuests = aList,
                waitingGuests = wList
            )
        }
        val individualAssigned = assigned.filter { it.groupId.isNullOrBlank() || it.groupId !in activeGroupIds }
        val individualWaiting = waiting.filter { it.groupId.isNullOrBlank() || it.groupId !in activeGroupIds }

        return GroupedGuestsPartition(
            groups = groups,
            individualAssigned = individualAssigned,
            individualWaiting = individualWaiting
        )
    }

    /**
     * Lista única de grupos familiares activos en sillas asignadas y en la cola de espera.
     */
    fun availableFamilyGroups(
        seatGroups: Map<String, SeatGroupInfo>,
        waitingGuests: List<WaitingGuest>
    ): List<SeatGroupInfo> {
        val byId = LinkedHashMap<String, SeatGroupInfo>()
        seatGroups.values.forEach { info ->
            val gid = info.groupId.trim()
            if (gid.isNotBlank()) {
                val label = sanitizeFriendName(info.groupLabel)
                val existing = byId[gid]
                if (existing == null || (existing.groupLabel.isNullOrBlank() && label != null)) {
                    byId[gid] = SeatGroupInfo(gid, label ?: existing?.groupLabel)
                }
            }
        }
        waitingGuests.forEach { guest ->
            val gid = guest.groupId?.trim().orEmpty()
            if (gid.isNotBlank()) {
                val label = sanitizeFriendName(guest.groupLabel)
                val existing = byId[gid]
                if (existing == null || (existing.groupLabel.isNullOrBlank() && label != null)) {
                    byId[gid] = SeatGroupInfo(gid, label ?: existing?.groupLabel)
                }
            }
        }
        return byId.values.toList()
    }

    /**
     * Crea un SeatGroupInfo con el nombre indicado o reutiliza uno existente si coincide el nombre.
     */
    fun createOrMatchSeatGroup(
        rawLabel: String?,
        existingGroups: List<SeatGroupInfo>
    ): SeatGroupInfo? {
        val cleanLabel = sanitizeFriendName(rawLabel) ?: return null
        val normalized = normalizeSearchText(cleanLabel)
        val matched = existingGroups.firstOrNull {
            val lbl = it.groupLabel ?: return@firstOrNull false
            normalizeSearchText(lbl) == normalized
        }
        return matched ?: SeatGroupInfo(
            groupId = "grp_${UUID.randomUUID().toString().replace("-", "").take(8)}",
            groupLabel = cleanLabel
        )
    }

    fun buildRows(
        side: AuditoriumSide,
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String> = emptyMap()
    ): List<AuditoriumRow> {
        val labels = if (side == AuditoriumSide.A) SIDE_A_ROWS else SIDE_B_ROWS
        // Side A numbers 1..10 from right to left (closest to central aisle -> outer wall)
        val seatNumbers = if (side == AuditoriumSide.A) {
            (SEATS_PER_ROW downTo 1).toList()
        } else {
            (1..SEATS_PER_ROW).toList()
        }
        return labels.map { rowLabel ->
            val seats = seatNumbers.map { number ->
                val id = seatId(rowLabel, number)
                val status = statuses[id] ?: SeatStatus.AVAILABLE
                val cleanName = if (status.supportsGuestName) sanitizeFriendName(seatNames[id]) else null
                AuditoriumSeat(
                    id = id,
                    side = side,
                    rowLabel = rowLabel,
                    seatNumber = number,
                    status = status,
                    friendName = cleanName
                )
            }
            AuditoriumRow(
                label = rowLabel,
                side = side,
                seats = seats
            )
        }
    }

    fun calculateSummary(statuses: Map<String, SeatStatus>): AuditoriumSummary {
        var occupied = 0
        var friends = 0
        var visits = 0
        val allLabels = SIDE_A_ROWS + SIDE_B_ROWS
        for (row in allLabels) {
            for (n in 1..SEATS_PER_ROW) {
                when (statuses[seatId(row, n)] ?: SeatStatus.AVAILABLE) {
                    SeatStatus.OCCUPIED -> occupied++
                    SeatStatus.FRIENDS -> friends++
                    SeatStatus.VISIT -> visits++
                    SeatStatus.AVAILABLE -> Unit
                }
            }
        }
        val total = allLabels.size * SEATS_PER_ROW
        return AuditoriumSummary(
            total = total,
            available = (total - occupied - friends - visits).coerceAtLeast(0),
            occupied = occupied,
            reservedFriends = friends,
            visits = visits
        )
    }

    fun setSeatStatus(
        statuses: Map<String, SeatStatus>,
        seatId: String,
        targetStatus: SeatStatus
    ): Map<String, SeatStatus> {
        return if (targetStatus == SeatStatus.AVAILABLE) {
            statuses - seatId
        } else {
            statuses + (seatId to targetStatus)
        }
    }

    fun cycleSeat(statuses: Map<String, SeatStatus>, seatId: String): Map<String, SeatStatus> {
        val current = statuses[seatId] ?: SeatStatus.AVAILABLE
        return setSeatStatus(statuses, seatId, current.next())
    }

    fun setRowStatus(
        statuses: Map<String, SeatStatus>,
        rowLabel: String,
        targetStatus: SeatStatus
    ): Map<String, SeatStatus> {
        val mutable = statuses.toMutableMap()
        for (n in 1..SEATS_PER_ROW) {
            val id = seatId(rowLabel, n)
            if (targetStatus == SeatStatus.AVAILABLE) {
                mutable.remove(id)
            } else {
                mutable[id] = targetStatus
            }
        }
        return mutable
    }

    fun cycleRowStatus(
        statuses: Map<String, SeatStatus>,
        rowLabel: String
    ): Map<String, SeatStatus> {
        val seatStatuses = (1..SEATS_PER_ROW).map { statuses[seatId(rowLabel, it)] ?: SeatStatus.AVAILABLE }
        val nextStatus = when {
            seatStatuses.all { it == SeatStatus.OCCUPIED } -> SeatStatus.FRIENDS
            seatStatuses.all { it == SeatStatus.FRIENDS } -> SeatStatus.VISIT
            seatStatuses.all { it == SeatStatus.VISIT } -> SeatStatus.AVAILABLE
            else -> SeatStatus.OCCUPIED
        }
        return setRowStatus(statuses, rowLabel, nextStatus)
    }

    fun pruneNames(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>
    ): Map<String, String> {
        if (seatNames.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        seatNames.forEach { (id, raw) ->
            if (statuses[id]?.supportsGuestName == true) {
                sanitizeFriendName(raw)?.let { result[id] = it }
            }
        }
        return result
    }

    fun pruneNamesOnStatusChange(
        previousStatuses: Map<String, SeatStatus>,
        nextStatuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>
    ): Map<String, String> {
        if (seatNames.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        seatNames.forEach { (id, raw) ->
            val prev = previousStatuses[id] ?: SeatStatus.AVAILABLE
            val next = nextStatuses[id] ?: SeatStatus.AVAILABLE
            if (next.supportsGuestName && prev == next) {
                sanitizeFriendName(raw)?.let { result[id] = it }
            }
        }
        return result
    }

    fun pruneGroups(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        seatGroups: Map<String, SeatGroupInfo>
    ): Map<String, SeatGroupInfo> {
        if (seatGroups.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, SeatGroupInfo>()
        seatGroups.forEach { (id, info) ->
            if (statuses[id]?.supportsGuestName == true &&
                !seatNames[id].isNullOrBlank() &&
                info.groupId.isNotBlank()
            ) {
                result[id] = SeatGroupInfo(
                    groupId = info.groupId.trim().take(24),
                    groupLabel = sanitizeFriendName(info.groupLabel)
                )
            }
        }
        return result
    }

    fun pruneGroupsOnStatusChange(
        previousStatuses: Map<String, SeatStatus>,
        nextStatuses: Map<String, SeatStatus>,
        nextNames: Map<String, String>,
        seatGroups: Map<String, SeatGroupInfo>
    ): Map<String, SeatGroupInfo> {
        if (seatGroups.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, SeatGroupInfo>()
        seatGroups.forEach { (id, info) ->
            val prev = previousStatuses[id] ?: SeatStatus.AVAILABLE
            val next = nextStatuses[id] ?: SeatStatus.AVAILABLE
            if (next.supportsGuestName && prev == next && !nextNames[id].isNullOrBlank() && info.groupId.isNotBlank()) {
                result[id] = info
            }
        }
        return result
    }

    fun serializeStateToJson(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String> = emptyMap(),
        waitingGuests: List<WaitingGuest> = emptyList(),
        seatGroups: Map<String, SeatGroupInfo> = emptyMap()
    ): String {
        val json = JSONObject()
        statuses.forEach { (key, value) ->
            if (value != SeatStatus.AVAILABLE) {
                json.put(key, value.code)
            }
        }
        val cleanNames = pruneNames(statuses, seatNames)
        if (cleanNames.isNotEmpty()) {
            val namesObj = JSONObject()
            cleanNames.forEach { (key, name) ->
                namesObj.put(key, name)
            }
            json.put(JSON_NAMES_KEY, namesObj)
        }
        val cleanGroups = pruneGroups(statuses, cleanNames, seatGroups)
        if (cleanGroups.isNotEmpty()) {
            val groupsObj = JSONObject()
            cleanGroups.forEach { (key, info) ->
                val obj = JSONObject()
                obj.put("g", info.groupId)
                if (!info.groupLabel.isNullOrBlank()) {
                    obj.put("gl", info.groupLabel)
                }
                groupsObj.put(key, obj)
            }
            json.put(JSON_GROUPS_KEY, groupsObj)
        }
        if (waitingGuests.isNotEmpty()) {
            val queueArr = JSONArray()
            waitingGuests.take(MAX_WAITING_GUESTS).forEach { guest ->
                val cleanName = sanitizeFriendName(guest.name)
                if (cleanName != null && guest.status.supportsDoorQueue) {
                    val obj = JSONObject()
                    obj.put("id", guest.id)
                    obj.put("n", cleanName)
                    obj.put("t", if (guest.status == SeatStatus.VISIT) "V" else "F")
                    if (guest.createdAtMillis > 0L) {
                        obj.put("ts", guest.createdAtMillis)
                    }
                    if (!guest.groupId.isNullOrBlank()) {
                        obj.put("g", guest.groupId)
                    }
                    if (!guest.groupLabel.isNullOrBlank()) {
                        obj.put("gl", guest.groupLabel)
                    }
                    queueArr.put(obj)
                }
            }
            if (queueArr.length() > 0) {
                json.put(JSON_QUEUE_KEY, queueArr)
            }
        }
        return json.toString()
    }

    fun serializeToJson(statuses: Map<String, SeatStatus>): String =
        serializeStateToJson(statuses, emptyMap(), emptyList(), emptyMap())

    fun deserializeStateFromJson(raw: String?): AuditoriumMapState {
        if (raw.isNullOrBlank()) return AuditoriumMapState()
        return runCatching {
            val json = JSONObject(raw)
            val statuses = mutableMapOf<String, SeatStatus>()
            val validIds = (SIDE_A_ROWS + SIDE_B_ROWS)
                .flatMap { row -> (1..SEATS_PER_ROW).map { seatId(row, it) } }
                .toSet()
            val keys = json.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key == JSON_NAMES_KEY || key == JSON_QUEUE_KEY || key == JSON_GROUPS_KEY) continue
                if (key in validIds) {
                    val status = SeatStatus.fromCode(json.optString(key))
                    if (status != SeatStatus.AVAILABLE) {
                        statuses[key] = status
                    }
                }
            }
            val names = mutableMapOf<String, String>()
            val namesObj = json.optJSONObject(JSON_NAMES_KEY)
            if (namesObj != null) {
                val nameKeys = namesObj.keys()
                while (nameKeys.hasNext()) {
                    val key = nameKeys.next()
                    if (key in validIds && statuses[key]?.supportsGuestName == true) {
                        sanitizeFriendName(namesObj.optString(key))?.let { names[key] = it }
                    }
                }
            }
            val groups = mutableMapOf<String, SeatGroupInfo>()
            val groupsObj = json.optJSONObject(JSON_GROUPS_KEY)
            if (groupsObj != null) {
                val groupKeys = groupsObj.keys()
                while (groupKeys.hasNext()) {
                    val key = groupKeys.next()
                    if (key in validIds && statuses[key]?.supportsGuestName == true && !names[key].isNullOrBlank()) {
                        val obj = groupsObj.optJSONObject(key) ?: continue
                        val gid = obj.optString("g").trim().take(24)
                        if (gid.isNotBlank()) {
                            groups[key] = SeatGroupInfo(
                                groupId = gid,
                                groupLabel = sanitizeFriendName(obj.optString("gl"))
                            )
                        }
                    }
                }
            }
            val queue = mutableListOf<WaitingGuest>()
            val queueArr = json.optJSONArray(JSON_QUEUE_KEY)
            if (queueArr != null) {
                for (i in 0 until queueArr.length().coerceAtMost(MAX_WAITING_GUESTS)) {
                    val obj = queueArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val cleanName = sanitizeFriendName(obj.optString("n"))
                    val typeCode = obj.optString("t")
                    val status = when {
                        typeCode.equals("V", ignoreCase = true) -> SeatStatus.VISIT
                        typeCode.equals("F", ignoreCase = true) -> SeatStatus.FRIENDS
                        else -> SeatStatus.fromCode(typeCode)
                    }
                    if (id.isNotBlank() && cleanName != null && status.supportsDoorQueue) {
                        queue.add(
                            WaitingGuest(
                                id = id,
                                name = cleanName,
                                status = status,
                                createdAtMillis = obj.optLong("ts", 0L),
                                groupId = obj.optString("g").takeIf { it.isNotBlank() },
                                groupLabel = obj.optString("gl").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
            AuditoriumMapState(
                seatStatuses = statuses.toMap(),
                seatNames = names.toMap(),
                waitingGuests = queue.toList(),
                seatGroups = groups.toMap()
            )
        }.getOrDefault(AuditoriumMapState())
    }

    fun serializeWaitingQueueJson(waitingGuests: List<WaitingGuest>): String =
        serializeStateToJson(
            statuses = emptyMap(),
            seatNames = emptyMap(),
            waitingGuests = waitingGuests,
            seatGroups = emptyMap()
        )

    fun deserializeWaitingQueueJson(raw: String?): List<WaitingGuest> =
        deserializeStateFromJson(raw).waitingGuests

    fun deserializeFromJson(raw: String?): Map<String, SeatStatus> =
        deserializeStateFromJson(raw).seatStatuses
}
