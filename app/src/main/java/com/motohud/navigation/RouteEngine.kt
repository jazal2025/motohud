package com.motohud.navigation

import android.content.Context
import com.motohud.data.ManeuverType
import java.io.File

/**
 * Pieza de la ruta: cada giro es un leg con su distancia y tipo de maniobra.
 */
data class RouteLeg(
    val distanceM: Double,
    val maneuver: ManeuverType,
    val streetName: String = "",
    /** Para rotondas: número de salida (1, 2, 3, 4...) */
    val exitNumber: Int = 0,
    /** Lat/Lon del punto donde ocurre la maniobra */
    val maneuverLat: Double = 0.0,
    val maneuverLon: Double = 0.0
)

data class RouteResult(
    val success: Boolean,
    val legs: List<RouteLeg> = emptyList(),
    val totalDistanceM: Double = 0.0,
    val errorMessage: String? = null
)

/**
 * Interfaz para motores de ruta. Implementaciones posibles:
 * - DemoRouteEngine: ruta sintética para validar UI
 * - (Futuro) ValhallaEngine: rutas reales offline con biblioteca nativa
 *
 * GraphHopper NO se incluye porque no funciona en Android (requiere APIs server-side).
 */
interface RouteEngine {

    /** Inicializa el motor con un archivo de mapa OSM (puede ser null). */
    suspend fun initialize(context: Context, mapFile: File?): Boolean

    /** true si el motor está listo para calcular rutas */
    val isReady: Boolean

    /**
     * Calcula una ruta entre dos puntos.
     * @param profile "moto" para carretera, "offroad" para pistas
     */
    suspend fun calculateRoute(
        fromLat: Double, fromLon: Double,
        toLat: Double, toLon: Double,
        profile: String = "moto"
    ): RouteResult

    /** Libera recursos */
    fun release()
}
