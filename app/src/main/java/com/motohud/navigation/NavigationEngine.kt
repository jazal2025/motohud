package com.motohud.navigation

import android.location.Location
import com.motohud.data.ManeuverType
import com.motohud.data.NavigationState
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class RoadbookItem(
    val index: Int,
    val distanceFromStartM: Float,
    val maneuver: ManeuverType,
    val note: String? = null
)

/**
 * Motor de seguimiento de ruta. Soporta dos fuentes:
 *  - Lista de RouteLeg (de DemoRouteEngine u otro motor real en el futuro)
 *  - Lista de puntos GPX (de un track importado)
 *
 * Avanza por la ruta a medida que el GPS se aproxima al siguiente waypoint.
 */
class NavigationEngine {

    private var routeLegs: List<RouteLeg> = emptyList()
    private var currentLegIndex: Int = 0

    private var gpxPoints: List<Pair<Double, Double>> = emptyList()
    private var gpxIndex: Int = 0

    private var lastState = NavigationState()

    fun setRoute(legs: List<RouteLeg>) {
        routeLegs = legs
        gpxPoints = emptyList()
        currentLegIndex = 0
        gpxIndex = 0
    }

    fun setRouteFromGpx(points: List<Pair<Double, Double>>) {
        if (points.size < 2) return
        gpxPoints = points
        routeLegs = emptyList()
        currentLegIndex = 0
        gpxIndex = 0
    }

    fun clearRoute() {
        routeLegs = emptyList()
        gpxPoints = emptyList()
        currentLegIndex = 0
        gpxIndex = 0
        lastState = NavigationState()
    }

    val hasRoute: Boolean
        get() = routeLegs.isNotEmpty() || gpxPoints.isNotEmpty()

    fun update(
        location: Location,
        speedKmh: Int,
        altitudeMeters: Int,
        slopePercent: Float,
        speedLimitKmh: Int
    ): NavigationState {
        val state = when {
            routeLegs.isNotEmpty() -> updateLegs(location, speedKmh, altitudeMeters, slopePercent, speedLimitKmh)
            gpxPoints.isNotEmpty() -> updateGpx(location, speedKmh, altitudeMeters, slopePercent, speedLimitKmh)
            else -> NavigationState(
                gpsFixed = true,
                speedKmh = speedKmh,
                altitudeMeters = altitudeMeters,
                slopePercent = slopePercent,
                speedLimitKmh = speedLimitKmh
            )
        }
        lastState = state
        return state
    }

    // ── Legs (DemoRouteEngine, etc.) ──────────────────────────────────────────

    private fun updateLegs(
        location: Location,
        speedKmh: Int,
        altitudeMeters: Int,
        slopePercent: Float,
        speedLimitKmh: Int
    ): NavigationState {

        advanceLegIfNeeded(location)

        val currentLeg = routeLegs.getOrNull(currentLegIndex)
            ?: return NavigationState(
                gpsFixed = true,
                speedKmh = speedKmh,
                altitudeMeters = altitudeMeters,
                slopePercent = slopePercent,
                speedLimitKmh = speedLimitKmh,
                currentManeuver = ManeuverType.ARRIVE,
                isNavigating = true
            )

        val nextLeg = routeLegs.getOrNull(currentLegIndex + 1)

        val distanceToCurrent = distanceTo(location, currentLeg).roundToInt()
        val distanceToNext = nextLeg?.distanceM?.roundToInt() ?: 0

        return NavigationState(
            gpsFixed = true,
            speedKmh = speedKmh,
            altitudeMeters = altitudeMeters,
            slopePercent = slopePercent,
            speedLimitKmh = speedLimitKmh,
            currentManeuver = currentLeg.maneuver,
            distanceToManeuverM = distanceToCurrent,
            nextManeuver = nextLeg?.maneuver ?: ManeuverType.ARRIVE,
            distanceToNextManeuverM = distanceToNext,
            nextStreetName = nextLeg?.streetName ?: "",
            isNavigating = true
        )
    }

    private fun advanceLegIfNeeded(location: Location) {
        val leg = routeLegs.getOrNull(currentLegIndex) ?: return
        val dist = distanceTo(location, leg)
        if (dist < ADVANCE_THRESHOLD_M && currentLegIndex < routeLegs.lastIndex) {
            currentLegIndex++
        }
    }

    private fun distanceTo(location: Location, leg: RouteLeg): Double {
        if (leg.maneuverLat == 0.0 && leg.maneuverLon == 0.0) return leg.distanceM
        val result = FloatArray(1)
        Location.distanceBetween(
            location.latitude, location.longitude,
            leg.maneuverLat, leg.maneuverLon,
            result
        )
        return result[0].toDouble()
    }

    // ── GPX ──────────────────────────────────────────────────────────────────

    private fun updateGpx(
        location: Location,
        speedKmh: Int,
        altitudeMeters: Int,
        slopePercent: Float,
        speedLimitKmh: Int
    ): NavigationState {
        val pts = gpxPoints

        if (gpxIndex >= pts.size - 1) {
            return NavigationState(
                gpsFixed = true,
                speedKmh = speedKmh,
                altitudeMeters = altitudeMeters,
                slopePercent = slopePercent,
                speedLimitKmh = speedLimitKmh,
                currentManeuver = ManeuverType.ARRIVE,
                isNavigating = true
            )
        }

        val (nextLat, nextLon) = pts[gpxIndex]
        val dist = distanceMeters(
            location.latitude, location.longitude,
            nextLat, nextLon
        )

        if (dist < GPX_ADVANCE_THRESHOLD_M) {
            gpxIndex++
        }

        // Calcular el bearing relativo: compara la dirección actual de movimiento
        // con la dirección hacia el siguiente punto. Esto da un giro relativo correcto
        // independientemente de hacia dónde mire el motorista en absoluto.
        val maneuver = computeRelativeManeuver(location, pts, gpxIndex)

        // Próximo waypoint para "siguiente giro"
        val (nextNextManeuver, nextNextDist) = if (gpxIndex + 1 < pts.size) {
            val (nl2, no2) = pts[gpxIndex + 1]
            val d2 = distanceMeters(nextLat, nextLon, nl2, no2).toInt()
            // Maniobra del siguiente: bearing del leg actual vs siguiente leg
            val m2 = computeBearingTransition(
                pts[(gpxIndex - 1).coerceAtLeast(0)],
                pts[gpxIndex],
                pts[gpxIndex + 1]
            )
            m2 to d2
        } else {
            ManeuverType.ARRIVE to 0
        }

        return NavigationState(
            gpsFixed = true,
            isNavigating = true,
            speedKmh = speedKmh,
            altitudeMeters = altitudeMeters,
            slopePercent = slopePercent,
            speedLimitKmh = speedLimitKmh,
            distanceToManeuverM = dist.toInt(),
            distanceToNextManeuverM = nextNextDist,
            currentManeuver = maneuver,
            nextManeuver = nextNextManeuver
        )
    }

    /** Calcula la maniobra del siguiente waypoint comparando bearings */
    private fun computeRelativeManeuver(
        currentLocation: Location,
        pts: List<Pair<Double, Double>>,
        nextIdx: Int
    ): ManeuverType {
        if (nextIdx >= pts.size) return ManeuverType.ARRIVE
        if (nextIdx >= pts.size - 1) return ManeuverType.ARRIVE

        // Bearing actual: posición → siguiente waypoint
        val (nextLat, nextLon) = pts[nextIdx]
        val bearingNow = bearingDegrees(
            currentLocation.latitude, currentLocation.longitude,
            nextLat, nextLon
        )

        // Bearing siguiente: siguiente waypoint → waypoint posterior
        val (afterLat, afterLon) = pts[nextIdx + 1]
        val bearingNext = bearingDegrees(nextLat, nextLon, afterLat, afterLon)

        return turnDeltaToManeuver(angleDelta(bearingNow, bearingNext))
    }

    private fun computeBearingTransition(
        from: Pair<Double, Double>,
        through: Pair<Double, Double>,
        to: Pair<Double, Double>
    ): ManeuverType {
        val b1 = bearingDegrees(from.first, from.second, through.first, through.second)
        val b2 = bearingDegrees(through.first, through.second, to.first, to.second)
        return turnDeltaToManeuver(angleDelta(b1, b2))
    }

    /** Diferencia entre dos ángulos, en rango (-180°, 180°]. + = derecha, - = izquierda. */
    private fun angleDelta(from: Float, to: Float): Float {
        var d = to - from
        while (d > 180f) d -= 360f
        while (d <= -180f) d += 360f
        return d
    }

    /** Mapea un cambio relativo de rumbo a una ManeuverType */
    private fun turnDeltaToManeuver(delta: Float): ManeuverType = when {
        delta in -15f..15f      -> ManeuverType.STRAIGHT
        delta in 15f..45f       -> ManeuverType.SLIGHT_RIGHT
        delta in 45f..120f      -> ManeuverType.TURN_RIGHT
        delta in 120f..170f     -> ManeuverType.SHARP_RIGHT
        delta in -45f..-15f     -> ManeuverType.SLIGHT_LEFT
        delta in -120f..-45f    -> ManeuverType.TURN_LEFT
        delta in -170f..-120f   -> ManeuverType.SHARP_LEFT
        else                    -> ManeuverType.U_TURN
    }

    /** Roadbook estilo Dakar: lista de giros a lo largo de la ruta GPX. */
    fun getRoadbook(): List<RoadbookItem> {
        if (gpxPoints.isEmpty()) return emptyList()
        val list = mutableListOf<RoadbookItem>()
        var acc = 0f
        for (i in 1 until gpxPoints.size - 1) {
            val (a, b, c) = Triple(gpxPoints[i - 1], gpxPoints[i], gpxPoints[i + 1])
            val d = distanceMeters(a.first, a.second, b.first, b.second)
            acc += d
            val maneuver = computeBearingTransition(a, b, c)
            if (maneuver != ManeuverType.STRAIGHT) {
                list.add(RoadbookItem(
                    index = i,
                    distanceFromStartM = acc,
                    maneuver = maneuver
                ))
            }
        }
        return list
    }

    // ── Geometría ────────────────────────────────────────────────────────────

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

    private fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val dLon = Math.toRadians(lon2 - lon1)
        val y = sin(dLon) * cos(Math.toRadians(lat2))
        val x = cos(Math.toRadians(lat1)) * sin(Math.toRadians(lat2)) -
                sin(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * cos(dLon)
        return ((Math.toDegrees(atan2(y, x)) + 360) % 360).toFloat()
    }

    companion object {
        private const val ADVANCE_THRESHOLD_M = 25.0
        private const val GPX_ADVANCE_THRESHOLD_M = 12.0f
    }
}
