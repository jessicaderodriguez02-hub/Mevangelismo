package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Coordenadas aproximadas de referencia para los municipios solicitados en el departamento de Ahuachapán.
 */
data class SemillaZonePreset(
    val id: String,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val defaultZoom: Int = 14
)

object SemillaGeo {
    const val DEFAULT_CENTER_LAT = 13.9630
    const val DEFAULT_CENTER_LNG = -89.7940
    const val DEFAULT_CENTER_ZOOM = 12

    val ZONE_PRESETS: List<SemillaZonePreset> = listOf(
        SemillaZonePreset(
            id = "atiquizaya",
            name = "Atiquizaya",
            latitude = 13.9769,
            longitude = -89.7525,
            defaultZoom = 14
        ),
        SemillaZonePreset(
            id = "turin",
            name = "Turín",
            latitude = 13.9619,
            longitude = -89.7825,
            defaultZoom = 15
        ),
        SemillaZonePreset(
            id = "san_lorenzo",
            name = "San Lorenzo",
            latitude = 14.0189,
            longitude = -89.7767,
            defaultZoom = 14
        ),
        SemillaZonePreset(
            id = "llano_dona_maria",
            name = "Llano Doña María",
            latitude = 13.9378,
            longitude = -89.8114,
            defaultZoom = 14
        ),
        SemillaZonePreset(
            id = "ahuachapan",
            name = "Ahuachapán",
            latitude = 13.9214,
            longitude = -89.8450,
            defaultZoom = 14
        )
    )

    fun isValidCoordinates(latitude: Double?, longitude: Double?): Boolean {
        if (latitude == null || longitude == null) return false
        if (latitude.isNaN() || longitude.isNaN() || latitude.isInfinite() || longitude.isInfinite()) {
            return false
        }
        return latitude in -90.0..90.0 && longitude in -180.0..180.0
    }

    fun parseCoordinate(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun formatCoord(value: Double): String = String.format(java.util.Locale.US, "%.5f", value)

    fun nearestZoneName(latitude: Double, longitude: Double): String {
        return ZONE_PRESETS.minByOrNull { preset ->
            val dLat = preset.latitude - latitude
            val dLng = preset.longitude - longitude
            dLat * dLat + dLng * dLng
        }?.name ?: "Ahuachapán"
    }
}

/**
 * Grupo en hogar ("Semilla") almacenado en `/semillas/{semillaId}`.
 */
@Keep
@IgnoreExtraProperties
data class Semilla(
    @DocumentId val id: String = "",
    val name: String = "",
    val zone: String = "Ahuachapán",
    val address: String = "",
    val meetingSchedule: String = "",
    val latitude: Double = SemillaGeo.DEFAULT_CENTER_LAT,
    val longitude: Double = SemillaGeo.DEFAULT_CENTER_LNG,
    val leaderUid: String? = null,
    val leaderName: String? = null,
    val leaderPhone: String? = null,
    val active: Boolean = true,
    val acceptancesCount: Int = 0,
    val reconciliationsCount: Int = 0,
    val totalDecisionsCount: Int = 0,
    val lastDecisionAtMillis: Long? = null,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val safeTotalCount: Int
        get() = maxOf(totalDecisionsCount, acceptancesCount + reconciliationsCount)
}

/**
 * Datos de entrada para crear o editar una Semilla.
 */
data class SemillaDraft(
    val id: String? = null,
    val name: String,
    val zone: String,
    val address: String,
    val meetingSchedule: String,
    val latitude: Double,
    val longitude: Double,
    val leaderUid: String? = null,
    val leaderName: String? = null,
    val leaderPhone: String? = null,
    val active: Boolean = true
)

/**
 * Elemento clasificado de estadísticas y crecimiento por Semilla.
 */
data class SemillaRankingItem(
    val rank: Int,
    val semilla: Semilla,
    val acceptances: Int,
    val reconciliations: Int,
    val total: Int,
    val last7Days: Int,
    val last30Days: Int,
    val sharePercentage: Int
)

/**
 * Logo mostrado en la ubicación de cada Semilla en el mapa (configurable solo por Super Admin).
 */
enum class SemillaLogoStyle(val value: String, val labelEs: String) {
    SEMILLA("semilla", "Logo de Semilla"),
    CHURCH("church", "Logo de la Iglesia");

    companion object {
        fun fromRaw(raw: String?): SemillaLogoStyle {
            return entries.firstOrNull { it.value.equals(raw?.trim(), ignoreCase = true) }
                ?: SEMILLA
        }
    }
}

object SemillaAnalytics {
    private const val DAY_MILLIS = 86_400_000L

    fun buildRanking(
        semillas: List<Semilla>,
        visibleDecisions: List<Decision>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<SemillaRankingItem> {
        if (semillas.isEmpty()) return emptyList()

        val decisionsBySemilla = visibleDecisions
            .filter { !it.semillaId.isNullOrBlank() }
            .groupBy { it.semillaId.orEmpty() }

        val sevenDaysAgo = nowMillis - (7L * DAY_MILLIS)
        val thirtyDaysAgo = nowMillis - (30L * DAY_MILLIS)

        val rawItems = semillas.map { semilla ->
            val linked = decisionsBySemilla[semilla.id].orEmpty()
            val linkedAcceptances = linked.count { it.parsedDecisionType == DecisionType.ACCEPTANCE }
            val linkedReconciliations = linked.count { it.parsedDecisionType == DecisionType.RECONCILIATION }

            // Usa el máximo entre los contadores globales en Firestore y los registros visibles en memoria
            // para evitar inconsistencias si un colaborador solo puede listar sus propios registros.
            val acceptances = maxOf(semilla.acceptancesCount, linkedAcceptances)
            val reconciliations = maxOf(semilla.reconciliationsCount, linkedReconciliations)
            val total = maxOf(semilla.totalDecisionsCount, acceptances + reconciliations)

            val last7 = linked.count { (it.registrationDate?.time ?: 0L) >= sevenDaysAgo }
            val last30 = linked.count { (it.registrationDate?.time ?: 0L) >= thirtyDaysAgo }

            Triple(semilla, Triple(acceptances, reconciliations, total), last7 to last30)
        }

        val grandTotal = rawItems.sumOf { it.second.third }.coerceAtLeast(1)

        return rawItems
            .sortedWith(
                compareByDescending<Triple<Semilla, Triple<Int, Int, Int>, Pair<Int, Int>>> { it.second.third }
                    .thenByDescending { it.third.second }
                    .thenByDescending { it.second.first }
                    .thenByDescending { it.first.lastDecisionAtMillis ?: 0L }
                    .thenBy { it.first.name.lowercase() }
            )
            .mapIndexed { index, (semilla, counts, recent) ->
                val (acceptances, reconciliations, total) = counts
                val (last7, last30) = recent
                SemillaRankingItem(
                    rank = index + 1,
                    semilla = semilla,
                    acceptances = acceptances,
                    reconciliations = reconciliations,
                    total = total,
                    last7Days = last7,
                    last30Days = last30,
                    sharePercentage = if (total == 0) 0 else ((total * 100.0) / grandTotal).toInt()
                )
            }
    }
}
