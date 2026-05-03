package com.motohud.navigation

import android.content.ContentResolver
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.InputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class GpxRoutePoint(
    val lat: Double,
    val lon: Double,
    val ele: Double?
)

data class GpxSummary(
    val points: List<GpxRoutePoint>,
    val totalDistanceM: Float,
    val totalAscentM: Int,
    val totalDescentM: Int
)

/**
 * Importador de archivos GPX usando XmlPullParser nativo de Android.
 *
 * No requiere ninguna librería externa. Soporta:
 *  - <trk><trkseg><trkpt lat=".." lon=".."><ele>..</ele></trkpt> (tracks)
 *  - <rte><rtept lat=".." lon=".."><ele>..</ele></rtept> (rutas)
 *  - <wpt lat=".." lon=".."><ele>..</ele></wpt> (waypoints, fallback)
 *
 * Si hay tracks, prioriza tracks. Si no hay, usa routes. Si no, waypoints.
 */
object GpxImporter {

    fun loadRouteWithSummary(
        resolver: ContentResolver,
        uri: Uri
    ): GpxSummary? {
        val input: InputStream = resolver.openInputStream(uri) ?: return null
        return input.use { stream ->
            val tracks = mutableListOf<GpxRoutePoint>()
            val routes = mutableListOf<GpxRoutePoint>()
            val waypoints = mutableListOf<GpxRoutePoint>()

            try {
                val parser: XmlPullParser = Xml.newPullParser()
                parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
                parser.setInput(stream, null)

                var event = parser.eventType
                var inTrkpt = false
                var inRtept = false
                var inWpt = false
                var currentLat = 0.0
                var currentLon = 0.0
                var currentEle: Double? = null
                var lastText: String? = null

                while (event != XmlPullParser.END_DOCUMENT) {
                    when (event) {
                        XmlPullParser.START_TAG -> {
                            when (parser.name) {
                                "trkpt" -> {
                                    inTrkpt = true
                                    currentLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                                    currentLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                                    currentEle = null
                                }
                                "rtept" -> {
                                    inRtept = true
                                    currentLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                                    currentLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                                    currentEle = null
                                }
                                "wpt" -> {
                                    inWpt = true
                                    currentLat = parser.getAttributeValue(null, "lat")?.toDoubleOrNull() ?: 0.0
                                    currentLon = parser.getAttributeValue(null, "lon")?.toDoubleOrNull() ?: 0.0
                                    currentEle = null
                                }
                            }
                        }
                        XmlPullParser.TEXT -> {
                            lastText = parser.text
                        }
                        XmlPullParser.END_TAG -> {
                            when (parser.name) {
                                "ele" -> {
                                    currentEle = lastText?.trim()?.toDoubleOrNull()
                                }
                                "trkpt" -> {
                                    if (inTrkpt) {
                                        tracks.add(GpxRoutePoint(currentLat, currentLon, currentEle))
                                        inTrkpt = false
                                    }
                                }
                                "rtept" -> {
                                    if (inRtept) {
                                        routes.add(GpxRoutePoint(currentLat, currentLon, currentEle))
                                        inRtept = false
                                    }
                                }
                                "wpt" -> {
                                    if (inWpt) {
                                        waypoints.add(GpxRoutePoint(currentLat, currentLon, currentEle))
                                        inWpt = false
                                    }
                                }
                            }
                        }
                    }
                    event = parser.next()
                }
            } catch (e: Exception) {
                return@use null
            }

            // Prioridad: tracks > routes > waypoints
            val pts = when {
                tracks.size >= 2 -> tracks
                routes.size >= 2 -> routes
                waypoints.size >= 2 -> waypoints
                else -> return@use null
            }

            var dist = 0f
            var up = 0
            var down = 0
            for (i in 1 until pts.size) {
                dist += distanceMeters(
                    pts[i - 1].lat, pts[i - 1].lon,
                    pts[i].lat, pts[i].lon
                )
                val e1 = pts[i - 1].ele
                val e2 = pts[i].ele
                if (e1 != null && e2 != null) {
                    val d = (e2 - e1).toInt()
                    if (d > 0) up += d else down += -d
                }
            }

            GpxSummary(pts, dist, up, down)
        }
    }

    private fun distanceMeters(aLat: Double, aLon: Double, bLat: Double, bLon: Double): Float {
        val r = 6371000.0
        val dLat = Math.toRadians(bLat - aLat)
        val dLon = Math.toRadians(bLon - aLon)
        val a = sin(dLat / 2).pow(2.0) +
                cos(Math.toRadians(aLat)) *
                cos(Math.toRadians(bLat)) *
                sin(dLon / 2).pow(2.0)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (r * c).toFloat()
    }
}
