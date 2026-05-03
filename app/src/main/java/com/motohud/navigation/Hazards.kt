package com.motohud.navigation

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class HazardType { RADAR, CURVA_PELIGROSA }

data class HazardPoint(
    val lat: Double,
    val lon: Double,
    val type: HazardType,
    val description: String = ""
)

/**
 * Repositorio de hazards. Por defecto está vacío.
 * Para añadir radares/curvas peligrosas, edita la lista hazards o
 * carga desde un archivo JSON/CSV en almacenamiento externo.
 */
object HazardRepository {

    var hazards: List<HazardPoint> = emptyList()
        private set

    fun setHazards(list: List<HazardPoint>) {
        hazards = list
    }

    /** Devuelve el hazard más cercano y su distancia. null si no hay hazards. */
    fun nearestDistanceM(lat: Double, lon: Double): Pair<HazardPoint, Float>? {
        if (hazards.isEmpty()) return null
        var best: HazardPoint? = null
        var bestD = Float.MAX_VALUE
        for (h in hazards) {
            val d = distanceMeters(lat, lon, h.lat, h.lon)
            if (d < bestD) {
                bestD = d
                best = h
            }
        }
        return best?.let { it to bestD }
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val r = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(lat1)) *
                cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).toFloat()
    }
}
