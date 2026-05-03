package com.motohud.maps

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class DownloadProgress(
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val percent: Int = 0,
    val finished: Boolean = false,
    val error: String? = null
)

/**
 * Descarga archivos OSM (.osm.pbf) desde Geofabrik.
 *
 * Los archivos se guardan en:
 *   /Android/data/com.motohud/files/maps/
 *
 * También puedes copiar manualmente desde el PC:
 *   adb push spain-latest.osm.pbf /sdcard/Android/data/com.motohud/files/maps/
 */
object MapDownloader {

    val SPAIN_REGIONS: Map<String, String> = linkedMapOf(
        "España completa"      to "https://download.geofabrik.de/europe/spain-latest.osm.pbf",
        "Castilla y León"      to "https://download.geofabrik.de/europe/spain/castilla-y-leon-latest.osm.pbf",
        "Andalucía"            to "https://download.geofabrik.de/europe/spain/andalucia-latest.osm.pbf",
        "Cataluña"             to "https://download.geofabrik.de/europe/spain/cataluna-latest.osm.pbf",
        "Comunidad Valenciana" to "https://download.geofabrik.de/europe/spain/comunidad-valenciana-latest.osm.pbf",
        "Galicia"              to "https://download.geofabrik.de/europe/spain/galicia-latest.osm.pbf",
        "País Vasco"           to "https://download.geofabrik.de/europe/spain/pais-vasco-latest.osm.pbf",
        "Aragón"               to "https://download.geofabrik.de/europe/spain/aragon-latest.osm.pbf",
        "Asturias"             to "https://download.geofabrik.de/europe/spain/asturias-latest.osm.pbf",
        "Cantabria"            to "https://download.geofabrik.de/europe/spain/cantabria-latest.osm.pbf",
        "Castilla-La Mancha"   to "https://download.geofabrik.de/europe/spain/castilla-la-mancha-latest.osm.pbf",
        "Madrid"               to "https://download.geofabrik.de/europe/spain/madrid-latest.osm.pbf",
        "Navarra"              to "https://download.geofabrik.de/europe/spain/navarra-latest.osm.pbf",
        "La Rioja"             to "https://download.geofabrik.de/europe/spain/la-rioja-latest.osm.pbf",
        "Murcia"               to "https://download.geofabrik.de/europe/spain/murcia-latest.osm.pbf",
        "Extremadura"          to "https://download.geofabrik.de/europe/spain/extremadura-latest.osm.pbf",
        "Islas Baleares"       to "https://download.geofabrik.de/europe/spain/islas-baleares-latest.osm.pbf",
        "Islas Canarias"       to "https://download.geofabrik.de/europe/spain/islas-canarias-latest.osm.pbf"
    )

    /**
     * Descarga un mapa emitiendo progreso como Flow.
     * Si el archivo ya existe con tamaño razonable, no lo descarga de nuevo.
     */
    fun downloadRegion(
        context: Context,
        url: String
    ): Flow<DownloadProgress> = flow {

        val mapsDir = File(context.getExternalFilesDir(null), "maps").apply { mkdirs() }
        val fileName = url.substringAfterLast("/")
        val targetFile = File(mapsDir, fileName)
        val tempFile = File(mapsDir, "$fileName.tmp")

        if (targetFile.exists() && targetFile.length() > 1024 * 1024) {
            emit(
                DownloadProgress(
                    bytesDownloaded = targetFile.length(),
                    totalBytes = targetFile.length(),
                    percent = 100,
                    finished = true
                )
            )
            return@flow
        }

        var connection: HttpURLConnection? = null
        try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "MotoHUD/1.0")
            }
            connection.connect()

            if (connection.responseCode !in 200..299) {
                emit(DownloadProgress(error = "HTTP ${connection.responseCode}"))
                return@flow
            }

            val totalBytes = connection.contentLengthLong
            var downloaded = 0L
            var lastEmittedPercent = -1

            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var read = input.read(buffer)
                    while (read != -1) {
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (totalBytes > 0) {
                            val percent = (downloaded * 100 / totalBytes).toInt()
                            if (percent != lastEmittedPercent) {
                                emit(DownloadProgress(downloaded, totalBytes, percent))
                                lastEmittedPercent = percent
                            }
                        }
                        read = input.read(buffer)
                    }
                }
            }

            tempFile.renameTo(targetFile)
            emit(DownloadProgress(downloaded, totalBytes, 100, finished = true))

        } catch (e: Exception) {
            try { tempFile.delete() } catch (_: Exception) {}
            emit(DownloadProgress(error = e.message ?: "Error de descarga"))
        } finally {
            connection?.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    fun getDownloadedMaps(context: Context): List<File> {
        val mapsDir = File(context.getExternalFilesDir(null), "maps")
        return mapsDir.listFiles()?.filter { it.extension == "pbf" } ?: emptyList()
    }

    fun deleteMap(context: Context, fileName: String): Boolean {
        val file = File(File(context.getExternalFilesDir(null), "maps"), fileName)
        return file.delete()
    }
}
