package com.example.controldeasistencia

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import java.util.Locale

val VerdeOk = Color(0xFF4CAF50)
val NaranjaAlerta = Color(0xFFFF9800)
val RojoError = Color(0xFFF44336)

fun colorDeMensaje(tipo: TipoMensaje): Color = when (tipo) {
    TipoMensaje.INFO -> Color.Gray
    TipoMensaje.EXITO -> VerdeOk
    TipoMensaje.ALERTA -> NaranjaAlerta
    TipoMensaje.ERROR -> RojoError
}

/** Tarjeta de jornada compartida por el empleado y el administrador (antes estaba duplicada). */
@Composable
fun TarjetaJornada(jornada: Jornada, mostrarHoras: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = jornada.fecha, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = jornada.estatus,
                    color = if (jornada.estatus == AsistenciaReglas.ESTATUS_TARDANZA) NaranjaAlerta else VerdeOk,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            val salida = if (jornada.estaAbierta) "En curso" else jornada.horaSalida
            Text(
                text = "Entrada: ${jornada.horaEntrada}  |  Salida: $salida",
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
            if (mostrarHoras) {
                Text(
                    text = "Trabajado: ${String.format(Locale.US, "%.2f", jornada.horasTrabajadas())} h",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
