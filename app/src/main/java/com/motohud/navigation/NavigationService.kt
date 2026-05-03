package com.motohud.navigation

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.speech.tts.TextToSpeech
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.motohud.MainActivity
import com.motohud.R
import com.motohud.data.NavigationState
import com.motohud.location.GpsTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

/**
 * Foreground service que mantiene activos:
 *  - GPS (con WakeLock parcial para que no se duerma con la pantalla apagada)
 *  - Motor de navegación
 *  - TTS para avisos por voz
 *  - Detector de hazards (radares, curvas peligrosas)
 *
 * Se vincula desde la Activity para que el HUD lea el StateFlow en tiempo real.
 */
class NavigationService : Service(), TextToSpeech.OnInitListener {

    inner class LocalBinder : Binder() {
        fun getService(): NavigationService = this@NavigationService
    }

    private val binder = LocalBinder()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private lateinit var gpsTracker: GpsTracker
    private val navigationEngine = NavigationEngine()
    private var routeEngine: RouteEngine = DemoRouteEngine()

    private var wakeLock: PowerManager.WakeLock? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var lastHazardId: Int? = null
    private var lastManeuverSpoken: String? = null

    private val _navState = MutableStateFlow(NavigationState())
    val navState: StateFlow<NavigationState> = _navState

    private var observingGps = false
    private var routerInitialized = false
    private var currentSpeedLimit = 90

    override fun onCreate() {
        super.onCreate()

        // 1) Foreground PRIMERO — Android 12+ requiere startForeground en los primeros segundos
        createNotificationChannel()
        startInForeground()

        // 2) Resto de inicializaciones
        try {
            gpsTracker = GpsTracker(this)
            acquireWakeLock()
            tts = TextToSpeech(this, this)
        } catch (e: Exception) {
            Log.e(TAG, "Error en onCreate: ${e.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val started = gpsTracker.start()
        if (started) {
            observeGps()
        } else {
            Log.w(TAG, "GPS no disponible o sin permisos")
            _navState.value = _navState.value.copy(
                gpsFixed = false,
                errorMessage = "GPS no disponible"
            )
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onDestroy() {
        try { gpsTracker.stop() } catch (_: Exception) {}
        try { routeEngine.release() } catch (_: Exception) {}
        releaseWakeLock()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {}
        scope.cancel()
        super.onDestroy()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("es", "ES")
            ttsReady = true
        }
    }

    // ── GPS observation ──────────────────────────────────────────────────────

    private fun observeGps() {
        if (observingGps) return
        observingGps = true

        scope.launch {
            gpsTracker.gpsData.collectLatest { gps ->
                if (!gps.fixed) {
                    _navState.value = _navState.value.copy(gpsFixed = false)
                    return@collectLatest
                }

                val loc = Location("gps").apply {
                    latitude = gps.latitude
                    longitude = gps.longitude
                    altitude = gps.altitudeMeters.toDouble()
                    speed = gps.speedKmh / 3.6f
                }

                val newState = navigationEngine.update(
                    location = loc,
                    speedKmh = gps.speedKmh,
                    altitudeMeters = gps.altitudeMeters,
                    slopePercent = gps.slopePercent,
                    speedLimitKmh = currentSpeedLimit
                )
                _navState.value = newState

                checkHazards(gps.latitude, gps.longitude)
                maybeSpeakManeuver(newState)
            }
        }
    }

    private fun maybeSpeakManeuver(state: NavigationState) {
        if (!state.isNavigating || !ttsReady) return
        val dist = state.distanceToManeuverM
        val key = "${state.currentManeuver.name}@${dist / 50}" // re-anuncia cada 50m bucket
        if (dist in 80..250 && key != lastManeuverSpoken) {
            lastManeuverSpoken = key
            speak("Giro ${state.currentManeuver.toSpanish()} en $dist metros")
        }
    }

    private fun checkHazards(lat: Double, lon: Double) {
        if (!ttsReady) return
        val pair = HazardRepository.nearestDistanceM(lat, lon) ?: return
        val (hazard, dist) = pair
        if (dist < 250 && hazard.hashCode() != lastHazardId) {
            lastHazardId = hazard.hashCode()
            when (hazard.type) {
                HazardType.RADAR -> speak("Radar a ${dist.toInt()} metros")
                HazardType.CURVA_PELIGROSA -> speak("Curva peligrosa en ${dist.toInt()} metros")
            }
        }
    }

    private fun speak(text: String) {
        try {
            tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "nav-${System.currentTimeMillis()}")
        } catch (_: Exception) {}
    }

    // ── Public API ───────────────────────────────────────────────────────────

    fun setRouteEngine(engine: RouteEngine) {
        try { routeEngine.release() } catch (_: Exception) {}
        routeEngine = engine
        routerInitialized = false
    }

    fun initializeRouter(mapFile: File?) {
        if (routerInitialized) return
        routerInitialized = true

        scope.launch(Dispatchers.IO) {
            _navState.value = _navState.value.copy(isCalculatingRoute = true)
            val ok = try {
                routeEngine.initialize(this@NavigationService, mapFile)
            } catch (e: Exception) {
                Log.e(TAG, "Error inicializando route engine", e)
                false
            }
            _navState.value = _navState.value.copy(
                isCalculatingRoute = false,
                errorMessage = if (!ok) "No se pudo inicializar el motor de rutas" else null
            )
        }
    }

    fun calculateRoute(toLat: Double, toLon: Double, profile: String = "moto") {
        val gps = gpsTracker.gpsData.value
        if (!gps.fixed) {
            _navState.value = _navState.value.copy(errorMessage = "Esperando señal GPS...")
            return
        }
        if (!routeEngine.isReady) {
            _navState.value = _navState.value.copy(errorMessage = "Motor de rutas no inicializado")
            return
        }

        scope.launch(Dispatchers.IO) {
            _navState.value = _navState.value.copy(isCalculatingRoute = true)

            val result = try {
                routeEngine.calculateRoute(
                    fromLat = gps.latitude, fromLon = gps.longitude,
                    toLat = toLat, toLon = toLon,
                    profile = profile
                )
            } catch (e: Exception) {
                Log.e(TAG, "Error calculando ruta", e)
                RouteResult(success = false, errorMessage = e.message)
            }

            if (result.success) {
                navigationEngine.setRoute(result.legs)
                _navState.value = _navState.value.copy(
                    isCalculatingRoute = false,
                    isNavigating = true,
                    errorMessage = null
                )
                if (ttsReady) speak("Ruta calculada")
            } else {
                _navState.value = _navState.value.copy(
                    isCalculatingRoute = false,
                    errorMessage = result.errorMessage ?: "Error calculando ruta"
                )
            }
        }
    }

    fun importGpxRoute(uri: Uri) {
        scope.launch(Dispatchers.IO) {
            _navState.value = _navState.value.copy(
                isCalculatingRoute = true,
                errorMessage = null
            )

            val summary = try {
                GpxImporter.loadRouteWithSummary(contentResolver, uri)
            } catch (e: Exception) {
                Log.e(TAG, "Error importando GPX", e)
                null
            }

            if (summary == null || summary.points.isEmpty()) {
                _navState.value = _navState.value.copy(
                    isCalculatingRoute = false,
                    errorMessage = "GPX vacío o no válido"
                )
                return@launch
            }

            navigationEngine.setRouteFromGpx(
                summary.points.map { it.lat to it.lon }
            )

            _navState.value = _navState.value.copy(
                isCalculatingRoute = false,
                isNavigating = true,
                errorMessage = null
            )

            if (ttsReady) {
                speak("Ruta GPX cargada. Distancia ${(summary.totalDistanceM / 1000f).toInt()} kilómetros")
            }
        }
    }

    fun stopNavigation() {
        navigationEngine.clearRoute()
        _navState.value = _navState.value.copy(isNavigating = false)
    }

    fun updateSpeedLimit(kmh: Int) {
        currentSpeedLimit = kmh.coerceAtLeast(0)
        _navState.value = _navState.value.copy(speedLimitKmh = currentSpeedLimit)
    }

    // ── Foreground & WakeLock ────────────────────────────────────────────────

    private fun startInForeground() {
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                else 0
            )
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo iniciar foreground service", e)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "MotoHUD::NavigationWakeLock"
        ).apply {
            setReferenceCounted(false)
            acquire(WAKE_LOCK_TIMEOUT_MS)
        }
    }

    private fun releaseWakeLock() {
        try {
            wakeLock?.takeIf { it.isHeld }?.release()
        } catch (_: Exception) {}
        wakeLock = null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notif_channel_desc)
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
        }
        getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pi = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(getString(R.string.notif_text))
            .setSmallIcon(R.drawable.ic_hud_notification)
            .setContentIntent(pi)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val TAG = "NavigationService"
        private const val CHANNEL_ID = "motohud_navigation"
        private const val NOTIFICATION_ID = 1
        private const val WAKE_LOCK_TIMEOUT_MS = 8 * 60 * 60 * 1000L // 8h safety
    }
}

private fun com.motohud.data.ManeuverType.toSpanish(): String = when (this) {
    com.motohud.data.ManeuverType.STRAIGHT      -> "recto"
    com.motohud.data.ManeuverType.TURN_RIGHT    -> "a la derecha"
    com.motohud.data.ManeuverType.TURN_LEFT     -> "a la izquierda"
    com.motohud.data.ManeuverType.SLIGHT_RIGHT  -> "ligero a la derecha"
    com.motohud.data.ManeuverType.SLIGHT_LEFT   -> "ligero a la izquierda"
    com.motohud.data.ManeuverType.SHARP_RIGHT   -> "cerrado a la derecha"
    com.motohud.data.ManeuverType.SHARP_LEFT    -> "cerrado a la izquierda"
    com.motohud.data.ManeuverType.U_TURN        -> "media vuelta"
    com.motohud.data.ManeuverType.ROUNDABOUT_1,
    com.motohud.data.ManeuverType.ROUNDABOUT_2,
    com.motohud.data.ManeuverType.ROUNDABOUT_3,
    com.motohud.data.ManeuverType.ROUNDABOUT_4  -> "rotonda"
    com.motohud.data.ManeuverType.EXIT_RAMP_RIGHT -> "salida a la derecha"
    com.motohud.data.ManeuverType.EXIT_RAMP_LEFT  -> "salida a la izquierda"
    com.motohud.data.ManeuverType.ARRIVE          -> "destino"
    com.motohud.data.ManeuverType.UNKNOWN         -> "recto"
}
