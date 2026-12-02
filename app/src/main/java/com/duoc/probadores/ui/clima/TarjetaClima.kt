package com.duoc.probadores.ui.clima

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Tarjeta "Clima en la tienda" del panel. Muestra los datos que llegan de la API externa (Open-Meteo)
 * y un consejo para el personal. Solo dibuja: toda la lógica está en [ClimaViewModel].
 */
@Composable
fun TarjetaClima(estado: ClimaViewModel.EstadoClima, onActualizar: () -> Unit) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Cloud, contentDescription = null)
                    Text("Clima en la tienda", fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onActualizar) { Text("Actualizar") }
            }
            when (estado) {
                is ClimaViewModel.EstadoClima.Cargando ->
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))

                is ClimaViewModel.EstadoClima.Listo -> {
                    val c = estado.clima
                    Text(
                        "${"%.1f".format(c.temperatura)} °C · ${c.descripcion}",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Precipitación: ${"%.1f".format(c.precipitacion)} mm", style = MaterialTheme.typography.bodySmall)
                    Text(c.recomendacion, style = MaterialTheme.typography.bodyMedium)
                }

                is ClimaViewModel.EstadoClima.Error ->
                    Text(estado.mensaje, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
