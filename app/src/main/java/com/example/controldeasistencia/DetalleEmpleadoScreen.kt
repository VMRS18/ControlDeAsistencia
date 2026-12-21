package com.example.controldeasistencia

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleEmpleadoScreen(
    idEmpleado: String,
    correoEmpleado: String,
    onVolver: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val vm: DetalleEmpleadoViewModel = viewModel(key = "detalle_$idEmpleado") {
        DetalleEmpleadoViewModel(FirestoreAsistenciaRepository(), FirestorePersonalRepository(appContext), idEmpleado)
    }
    var confirmarBaja by remember { mutableStateOf(false) }

    LaunchedEffect(idEmpleado) { vm.cargar() }
    LaunchedEffect(vm.dadoDeBaja) {
        if (vm.dadoDeBaja) {
            Toast.makeText(context, "Empleado dado de baja. Su historial se conserva.", Toast.LENGTH_LONG).show()
            onVolver()
        }
    }
    LaunchedEffect(vm.error) { vm.error?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() } }

    if (confirmarBaja) {
        AlertDialog(
            onDismissRequest = { confirmarBaja = false },
            title = { Text("Dar de baja") },
            text = { Text("¿Dar de baja a $correoEmpleado? Ya no podrá iniciar sesión, pero su historial de jornadas se conservará.") },
            confirmButton = {
                TextButton(onClick = { confirmarBaja = false; vm.darDeBaja() }) { Text("Dar de baja", color = RojoError) }
            },
            dismissButton = { TextButton(onClick = { confirmarBaja = false }) { Text("Cancelar") } }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(correoEmpleado.substringBefore("@")) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    IconButton(onClick = { confirmarBaja = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Dar de baja", tint = RojoError)
                    }
                }
            )
        }
    ) { paddingValues ->
        if (vm.cargando) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val resumen = vm.resumen
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    Text("Resumen de la semana actual", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Horas trabajadas esta semana: ${String.format(Locale.US, "%.1f", resumen.totalHoras)} h",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
                item { GraficoPuntualidad(resumen.aTiempo, resumen.tardanzas) }
                item { GraficoHorasSemana(resumen.horasPorDia) }
                item { Text("Historial diario de horas", style = MaterialTheme.typography.titleSmall) }
                items(vm.jornadas, key = { it.id }) { jornada -> TarjetaJornada(jornada, mostrarHoras = true) }
            }
        }
    }
}

@Composable
private fun GraficoPuntualidad(aTiempo: Int, tardanzas: Int) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Puntualidad vs. tardanzas (historial)", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(16.dp))
            val total = (aTiempo + tardanzas).toFloat()
            val anguloTardanza = if (total > 0f) tardanzas / total * 360f else 0f
            Canvas(modifier = Modifier.size(120.dp)) {
                if (total == 0f) {
                    drawCircle(color = Color.LightGray, style = Stroke(width = 24f))
                } else {
                    drawArc(VerdeOk, 0f, 360f - anguloTardanza, useCenter = false, style = Stroke(width = 28f))
                    drawArc(RojoError, 360f - anguloTardanza, anguloTardanza, useCenter = false, style = Stroke(width = 28f))
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("A tiempo: $aTiempo", style = MaterialTheme.typography.bodySmall, color = VerdeOk)
                Text("Tardanzas: $tardanzas", style = MaterialTheme.typography.bodySmall, color = RojoError)
            }
        }
    }
}

@Composable
private fun GraficoHorasSemana(horasPorDia: List<Float>) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Horas trabajadas (lunes a viernes)", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(20.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                val anchoBarra = 32.dp.toPx()
                val espacio = (size.width - anchoBarra * 5) / 6
                for (i in 0 until 5) {
                    // La proporción se limita a 0..1: la barra ya no sale del lienzo con más de 12 h.
                    val alto = AsistenciaReglas.proporcionBarra(horasPorDia.getOrElse(i) { 0f }) * size.height
                    val x = espacio + i * (anchoBarra + espacio)
                    drawRect(Color(0xFF2196F3), topLeft = Offset(x, size.height - alto), size = Size(anchoBarra, alto))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val dias = arrayOf("Lun", "Mar", "Mié", "Jue", "Vie")
                for (i in 0 until 5) {
                    Text(
                        text = "${dias[i]}\n${String.format(Locale.US, "%.1f", horasPorDia.getOrElse(i) { 0f })}h",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}
