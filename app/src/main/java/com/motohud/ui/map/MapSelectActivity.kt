package com.motohud.ui.map

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.location.LocationManager
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/**
 * Selección de destino en mapa interactivo OSM usando OSMDroid.
 *
 * - Pulsación corta sobre el mapa: coloca un marcador de destino
 * - Botón "Confirmar": cierra y devuelve lat/lon a la activity llamante
 * - Botón "Cancelar": cierra sin devolver nada
 *
 * Los tiles se descargan online y se cachean automáticamente, por lo que
 * tras la primera carga la zona funciona offline.
 */
class MapSelectActivity : ComponentActivity() {

    private lateinit var mapView: MapView
    private var marker: Marker? = null
    private var selectedLat: Double? = null
    private var selectedLon: Double? = null
    private lateinit var coordsLabel: TextView
    private lateinit var confirmBtn: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configurar OSMDroid: directorio de cache, user agent (requerido por la política OSM)
        val ctx = applicationContext
        val osmPrefs = ctx.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        Configuration.getInstance().load(ctx, osmPrefs)
        Configuration.getInstance().userAgentValue = packageName

        // Pantalla siempre encendida para HUD consistente
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // Layout: mapa arriba, barra inferior con coords y botones
        val root = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            background = ColorDrawable(Color.parseColor("#080808"))
        }

        mapView = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            setHorizontalMapRepetitionEnabled(false)
            setVerticalMapRepetitionEnabled(false)
            minZoomLevel = 4.0
            maxZoomLevel = 20.0
        }
        root.addView(mapView, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))

        // Centrar el mapa: si tenemos GPS, en la posición actual; si no, en Salamanca
        val initialPoint = getLastKnownLocation() ?: GeoPoint(40.9649, -5.6635)
        mapView.controller.setZoom(13.0)
        mapView.controller.setCenter(initialPoint)

        // Overlay de eventos: tap → colocar marcador
        val eventsOverlay = MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                p ?: return false
                placeMarker(p)
                return true
            }
            override fun longPressHelper(p: GeoPoint?): Boolean {
                p ?: return false
                placeMarker(p)
                return true
            }
        })
        mapView.overlays.add(0, eventsOverlay)

        // Barra inferior con coordenadas y botones
        val bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#CC080808"))
            setPadding(dp(16), dp(12), dp(16), dp(16))
        }
        val barParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.BOTTOM }

        coordsLabel = TextView(this).apply {
            text = getString(com.motohud.R.string.map_select_hint)
            setTextColor(Color.parseColor("#AAAAAA"))
            textSize = 13f
            setPadding(0, 0, 0, dp(8))
        }
        bottomBar.addView(coordsLabel)

        val buttonRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val cancelBtn = Button(this).apply {
            text = getString(com.motohud.R.string.cancel)
            setOnClickListener {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }
        buttonRow.addView(cancelBtn, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ).apply { rightMargin = dp(8) })

        confirmBtn = Button(this).apply {
            text = getString(com.motohud.R.string.confirm_destination)
            isEnabled = false
            setOnClickListener {
                val lat = selectedLat
                val lon = selectedLon
                if (lat != null && lon != null) {
                    val data = Intent().apply {
                        putExtra("lat", lat)
                        putExtra("lon", lon)
                    }
                    setResult(Activity.RESULT_OK, data)
                    finish()
                }
            }
        }
        buttonRow.addView(confirmBtn, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        ))

        bottomBar.addView(buttonRow)
        root.addView(bottomBar, barParams)

        setContentView(root)
    }

    private fun placeMarker(p: GeoPoint) {
        if (marker == null) {
            marker = Marker(mapView).apply {
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Destino"
            }
            mapView.overlays.add(marker)
        }
        marker?.position = p
        mapView.invalidate()

        selectedLat = p.latitude
        selectedLon = p.longitude
        coordsLabel.text = String.format(
            "Destino: %.5f, %.5f",
            p.latitude, p.longitude
        )
        confirmBtn.isEnabled = true
    }

    private fun getLastKnownLocation(): GeoPoint? {
        return try {
            val lm = getSystemService(LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            for (p in providers) {
                if (lm.isProviderEnabled(p)) {
                    @Suppress("MissingPermission")
                    val loc = lm.getLastKnownLocation(p)
                    if (loc != null) return GeoPoint(loc.latitude, loc.longitude)
                }
            }
            null
        } catch (_: SecurityException) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        mapView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        mapView.onDetach()
        super.onDestroy()
    }
}
