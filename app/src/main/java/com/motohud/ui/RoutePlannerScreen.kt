package com.motohud.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.motohud.ui.map.MapSelectActivity

@Composable
fun RoutePlannerScreen(
    viewModel: HudViewModel,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    var latText by remember { mutableStateOf(TextFieldValue("")) }
    var lonText by remember { mutableStateOf(TextFieldValue("")) }
    var error by remember { mutableStateOf<String?>(null) }
    var gpxUri by remember { mutableStateOf<Uri?>(null) }

    val gpxLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) gpxUri = uri
    }

    val mapLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == android.app.Activity.RESULT_OK && data != null) {
            val lat = data.getDoubleExtra("lat", Double.NaN)
            val lon = data.getDoubleExtra("lon", Double.NaN)
            if (!lat.isNaN() && !lon.isNaN()) {
                viewModel.calculateRoute(lat, lon)
                onClose()
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(8.dp)
        ) {
            Text(
                "Planificador de ruta",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Medium
            )

            Text(
                "Elige el destino en el mapa, introduce coordenadas o importa un GPX.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )

            Spacer(Modifier.height(8.dp))

            // Botón principal: abrir mapa
            Button(
                onClick = {
                    mapLauncher.launch(Intent(context, MapSelectActivity::class.java))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Elegir destino en el mapa")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text("Coordenadas manuales", fontWeight = FontWeight.Medium)
            OutlinedTextField(
                value = latText,
                onValueChange = { latText = it },
                label = { Text("Latitud (ej: 40.9649)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = lonText,
                onValueChange = { lonText = it },
                label = { Text("Longitud (ej: -5.6635)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                Text(
                    text = error!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            OutlinedButton(
                onClick = {
                    val lat = latText.text.replace(",", ".").toDoubleOrNull()
                    val lon = lonText.text.replace(",", ".").toDoubleOrNull()
                    when {
                        lat == null || lon == null -> error = "Coordenadas no válidas"
                        lat !in -90.0..90.0 || lon !in -180.0..180.0 ->
                            error = "Coordenadas fuera de rango"
                        else -> {
                            error = null
                            viewModel.calculateRoute(lat, lon)
                            onClose()
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Navegar a coordenadas")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

            Text("GPX", fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        gpxLauncher.launch(
                            arrayOf(
                                "application/gpx+xml",
                                "application/octet-stream",
                                "application/xml",
                                "text/xml",
                                "*/*"
                            )
                        )
                    }
                ) { Text("Seleccionar archivo") }

                if (gpxUri != null) {
                    Button(
                        onClick = {
                            viewModel.importGpx(gpxUri!!)
                            onClose()
                        }
                    ) { Text("Cargar GPX") }
                }
            }
            if (gpxUri != null) {
                Text(
                    "Archivo: ${gpxUri.toString().takeLast(40)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
            }

            Spacer(Modifier.weight(1f))

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        viewModel.stopNavigation()
                        onClose()
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Detener nav.") }

                OutlinedButton(
                    onClick = onClose,
                    modifier = Modifier.weight(1f)
                ) { Text("Cerrar") }
            }
        }
    }
}
