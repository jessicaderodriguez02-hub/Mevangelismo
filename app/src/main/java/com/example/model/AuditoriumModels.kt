package com.example.model

import org.json.JSONObject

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

data class AuditoriumMapState(
    val seatStatuses: Map<String, SeatStatus> = emptyMap(),
    val seatNames: Map<String, String> = emptyMap()
)

data class NamedFriendSeat(
    val seatId: String,
    val rowLabel: String,
    val seatNumber: Int,
    val side: AuditoriumSide,
    val name: String,
    val status: SeatStatus = SeatStatus.FRIENDS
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
    private const val JSON_NAMES_KEY = "_names"

    fun seatId(rowLabel: String, seatNumber: Int): String = "${rowLabel}_$seatNumber"

    fun sanitizeFriendName(raw: String?): String? =
        raw?.trim()?.replace(Regex("\\s+"), " ")?.take(MAX_FRIEND_NAME_LENGTH)?.takeIf { it.isNotBlank() }

    fun shortFriendLabel(name: String, maxChars: Int = 7): String {
        val firstToken = name.trim().substringBefore(' ').ifBlank { name.trim() }
        return if (firstToken.length <= maxChars) firstToken else firstToken.take((maxChars - 1).coerceAtLeast(1)) + "."
    }

    fun namedGuestsList(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>,
        filterStatus: SeatStatus? = null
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
                        result.add(NamedFriendSeat(id, rowLabel, n, side, name, status))
                    }
                }
            }
        }
        return result
    }

    fun namedFriendsList(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>
    ): List<NamedFriendSeat> = namedGuestsList(statuses, seatNames, SeatStatus.FRIENDS)

    fun namedVisitsList(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String>
    ): List<NamedFriendSeat> = namedGuestsList(statuses, seatNames, SeatStatus.VISIT)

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

    fun serializeStateToJson(
        statuses: Map<String, SeatStatus>,
        seatNames: Map<String, String> = emptyMap()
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
        return json.toString()
    }

    fun serializeToJson(statuses: Map<String, SeatStatus>): String =
        serializeStateToJson(statuses, emptyMap())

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
                if (key == JSON_NAMES_KEY) continue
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
            AuditoriumMapState(seatStatuses = statuses.toMap(), seatNames = names.toMap())
        }.getOrDefault(AuditoriumMapState())
    }

    fun deserializeFromJson(raw: String?): Map<String, SeatStatus> =
        deserializeStateFromJson(raw).seatStatuses
}
