package com.motohud.data

import java.util.Locale

/**
 * Tipos de maniobra que el HUD puede mostrar.
 * Cada valor se mapea a un Composable de flecha distinto.
 */
enum class ManeuverType {
    STRAIGHT,
    TURN_RIGHT,
    TURN_LEFT,
    SLIGHT_RIGHT,
    SLIGHT_LEFT,
    SHARP_RIGHT,
    SHARP_LEFT,
    U_TURN,
    ROUNDABOUT_1,
    ROUNDABOUT_2,
    ROUNDABOUT_3,
    ROUNDABOUT_4,
    EXIT_RAMP_RIGHT,
    EXIT_RAMP_LEFT,
    ARRIVE,
    UNKNOWN
}

/**
 * Estado completo del HUD. Fluye como StateFlow desde NavigationService → ViewModel → UI.
 * Todos los campos tienen valores por defecto seguros para cuando el GPS aún no ha fijado posición.
 */
data class NavigationState(

    /** Velocidad actual en km/h */
    val speedKmh: Int = 0,

    /** Altitud en metros sobre el nivel del mar */
    val altitudeMeters: Int = 0,

    /** Desnivel en porcentaje. Positivo = subida, negativo = bajada */
    val slopePercent: Float = 0f,

    /** Límite de velocidad de la vía actual */
    val speedLimitKmh: Int = 90,

    /** true si el GPS tiene fix válido */
    val gpsFixed: Boolean = false,

    /** Tipo de giro inmediato */
    val currentManeuver: ManeuverType = ManeuverType.STRAIGHT,

    /** Distancia hasta el giro actual en metros */
    val distanceToManeuverM: Int = 0,

    /** Tipo del giro siguiente */
    val nextManeuver: ManeuverType = ManeuverType.STRAIGHT,

    /** Distancia hasta el siguiente giro en metros */
    val distanceToNextManeuverM: Int = 0,

    /** Nombre de la calle del siguiente giro */
    val nextStreetName: String = "",

    /** true = navegación activa con ruta calculada */
    val isNavigating: Boolean = false,

    /** true = calculando ruta */
    val isCalculatingRoute: Boolean = false,

    /** Mensaje de error, null si todo OK */
    val errorMessage: String? = null
)

/** Locale fijo para que las distancias siempre usen coma como separador decimal */
private val SPANISH = Locale("es", "ES")

/** Formatea distancia: <1000m → ("380","m"); ≥1000m → ("1,2","km") */
fun formatDistance(meters: Int): Pair<String, String> {
    if (meters < 0) return Pair("0", "m")
    return if (meters < 1000) {
        Pair(meters.toString(), "m")
    } else {
        val km = meters / 1000.0
        Pair(String.format(SPANISH, "%.1f", km), "km")
    }
}

/** Formatea altitud con separador de miles: 1248 → "1.248" */
fun formatAltitude(meters: Int): String =
    String.format(SPANISH, "%,d", meters).replace(",", ".")

/** Formatea desnivel con signo: 6.2 → "+6,2%"; -3.4 → "-3,4%" */
fun formatSlope(slopePercent: Float): String {
    val sign = if (slopePercent >= 0f) "+" else ""
    return sign + String.format(SPANISH, "%.1f", slopePercent) + "%"
}
