package com.motohud

import android.app.Application
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import kotlin.system.exitProcess

class MotoHudApp : Application() {

    override fun onCreate() {
        super.onCreate()

        // Captura crashes globales y los guarda en un archivo accesible
        // para diagnóstico desde la carpeta /Android/data/com.motohud/files/
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val text = "Thread: ${thread.name}\n\n${sw}"
                Log.e(TAG, "CRASH: $text")

                getExternalFilesDir(null)?.let { dir ->
                    File(dir, "crash_log.txt").writeText(text)
                }
            } catch (_: Exception) {
                // No hacer nada si no podemos escribir el log
            }
            previousHandler?.uncaughtException(thread, throwable)
            exitProcess(2)
        }
    }

    companion object {
        private const val TAG = "MotoHudApp"
    }
}
