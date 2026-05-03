package com.motohud.ui

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.motohud.data.NavigationState
import com.motohud.navigation.NavigationService
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

/**
 * ViewModel que conecta NavigationService con la UI.
 * Vincula el servicio bajo demanda (no en init) para evitar
 * arrancar un foreground service antes de tener permisos.
 */
class HudViewModel(application: Application) : AndroidViewModel(application) {

    private val _navState = MutableStateFlow(NavigationState())
    val navState: StateFlow<NavigationState> = _navState

    private var navigationService: NavigationService? = null
    private var isBound = false
    private var observeJob: Job? = null
    private var serviceStarted = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val localBinder = binder as NavigationService.LocalBinder
            navigationService = localBinder.getService()
            isBound = true
            observeServiceState()
            initializeOfflineMaps()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            isBound = false
            navigationService = null
            observeJob?.cancel()
        }
    }

    /**
     * Arranca el servicio y se vincula. Llamar SOLO después de que
     * la Activity haya confirmado los permisos.
     */
    fun startService() {
        if (serviceStarted) return
        serviceStarted = true

        val app = getApplication<Application>()
        val intent = Intent(app, NavigationService::class.java)
        try {
            ContextCompat.startForegroundService(app, intent)
            app.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo arrancar NavigationService", e)
            _navState.value = _navState.value.copy(
                errorMessage = "Error al arrancar el servicio: ${e.message}"
            )
        }
    }

    private fun observeServiceState() {
        observeJob?.cancel()
        observeJob = viewModelScope.launch {
            navigationService?.navState?.collectLatest { state ->
                _navState.value = state
            }
        }
    }

    private fun initializeOfflineMaps() {
        val context = getApplication<Application>()
        val mapsDir = File(context.getExternalFilesDir(null), "maps").apply { mkdirs() }
        val mapFile = mapsDir.listFiles()?.firstOrNull { it.extension == "pbf" }
        // Si no hay archivo, el motor demo funcionará igualmente
        navigationService?.initializeRouter(mapFile)
    }

    fun calculateRoute(toLat: Double, toLon: Double, profile: String = "moto") {
        navigationService?.calculateRoute(toLat, toLon, profile)
    }

    fun importGpx(uri: Uri) {
        navigationService?.importGpxRoute(uri)
    }

    fun stopNavigation() {
        navigationService?.stopNavigation()
    }

    fun updateSpeedLimit(kmh: Int) {
        navigationService?.updateSpeedLimit(kmh)
    }

    override fun onCleared() {
        observeJob?.cancel()
        if (isBound) {
            try {
                getApplication<Application>().unbindService(connection)
            } catch (_: Exception) {}
            isBound = false
        }
        super.onCleared()
    }

    companion object {
        private const val TAG = "HudViewModel"
    }
}
