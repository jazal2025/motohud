package com.motohud.navigation

import android.content.Context
import com.motohud.data.ManeuverType
import java.io.File

/**
 * Motor de rutas de demostración. Genera una ruta sintética que recorre
 * todos los tipos de maniobra para validar el HUD sin necesidad de un
 * motor de rutas real.
 *
 * Las coordenadas de cada leg se calculan ofreciendo pequeños incrementos
 * sobre el punto de origen, de forma que el NavigationEngine puede ir
 * "avanzando" legs según el GPS se acerque a ellas.
 */
class DemoRouteEngine : RouteEngine {

    override var isReady: Boolean = false
        private set

    override suspend fun initialize(context: Context, mapFile: File?): Boolean {
        isReady = true
        return true
    }

    override suspend fun calculateRoute(
        fromLat: Double, fromLon: Double,
        toLat: Double, toLon: Double,
        profile: String
    ): RouteResult {

        // Genera secuencia de legs cubriendo todos los tipos de maniobra
        val legs = listOf(
            RouteLeg(
                distanceM = 380.0,
                maneuver = ManeuverType.TURN_RIGHT,
                streetName = "Av. de la Constitución",
                maneuverLat = fromLat + 0.003, maneuverLon = fromLon
            ),
            RouteLeg(
                distanceM = 1200.0,
                maneuver = ManeuverType.TURN_LEFT,
                streetName = "Calle Mayor",
                maneuverLat = fromLat + 0.005, maneuverLon = fromLon + 0.002
            ),
            RouteLeg(
                distanceM = 800.0,
                maneuver = ManeuverType.STRAIGHT,
                streetName = "N-630",
                maneuverLat = fromLat + 0.008, maneuverLon = fromLon + 0.002
            ),
            RouteLeg(
                distanceM = 2300.0,
                maneuver = ManeuverType.ROUNDABOUT_2,
                streetName = "Rotonda · 2ª salida",
                exitNumber = 2,
                maneuverLat = fromLat + 0.020, maneuverLon = fromLon + 0.005
            ),
            RouteLeg(
                distanceM = 600.0,
                maneuver = ManeuverType.SLIGHT_RIGHT,
                streetName = "Av. Salamanca",
                maneuverLat = fromLat + 0.025, maneuverLon = fromLon + 0.008
            ),
            RouteLeg(
                distanceM = 1500.0,
                maneuver = ManeuverType.EXIT_RAMP_RIGHT,
                streetName = "Salida 248 · A-66",
                maneuverLat = fromLat + 0.035, maneuverLon = fromLon + 0.012
            ),
            RouteLeg(
                distanceM = 3000.0,
                maneuver = ManeuverType.ROUNDABOUT_3,
                streetName = "Rotonda · 3ª salida",
                exitNumber = 3,
                maneuverLat = fromLat + 0.060, maneuverLon = fromLon + 0.020
            ),
            RouteLeg(
                distanceM = 200.0,
                maneuver = ManeuverType.ARRIVE,
                streetName = "Destino",
                maneuverLat = toLat, maneuverLon = toLon
            )
        )

        return RouteResult(
            success = true,
            legs = legs,
            totalDistanceM = legs.sumOf { it.distanceM }
        )
    }

    override fun release() {
        isReady = false
    }
}
