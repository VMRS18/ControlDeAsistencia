package com.example.controldeasistencia

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleEmpleadoScreen(
    idEmpleado: String,
    correoEmpleado: String,
    onVolver: () -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    var totalHorasTrabajadas by remember { mutableStateOf(0f) }
    var asistenciasATiempo by remember { mutableStateOf(0f) }
    var tardanzas by remember { mutableStateOf(0f) }
    var cargando by remember { mutableStateOf(true) }

    var listaJornadasReal by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    val horasPorDiaSemana = remember { mutableStateListOf(0f, 0f, 0f, 0f, 0f) } // Lun, Mar, Mie, Jue, Vie

    // Función matemática para calcular horas exactas entre Entrada y Salida
    fun calcularDiferenciaHoras(entrada: String, salida: String): Float {
        if (entrada.isEmpty() || salida.isEmpty()) return 0f
        return try {
            val format = SimpleDateFormat("HH:mm", Locale.getDefault())
            val dateEntrada = format.parse(entrada)
            val dateSalida = format.parse(salida)
            if (dateEntrada != null && dateSalida != null) {
                val diffMilisen = dateSalida.time - dateEntrada.time
                val diffMinutos = diffMilisen / (1000f * 60f)
                diffMinutos / 60f // Retornamos las horas con sus decimales exactos
            } else 0f
        } catch (e: Exception) { 0f }
    }

    LaunchedEffect(idEmpleado) {
        db.collection("jornadas")
            .whereEqualTo("empleado_id", idEmpleado)
            .get()
            .addOnSuccessListener { documentos ->
                var sumaTotalHoras = 0f
                var aTiempo = 0f
                var tarde = 0f
                val listaTmp = mutableListOf<Map<String, Any>>()

                // Inicializamos los acumuladores de los 5 días de la semana en 0 horas reales
                for (i in 0 until 5) horasPorDiaSemana[i] = 0f

                val sdfCal = Calendar.getInstance()
                val formatFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

                for (doc in documentos) {
                    val data = doc.data
                    listaTmp.add(data)

                    val estatus = doc.getString("estatus") ?: "A tiempo"
                    if (estatus.contains("Tardanza", ignoreCase = true)) tarde++ else aTiempo++

                    val entrada = doc.getString("hora_entrada") ?: ""
                    val salida = doc.getString("hora_salida") ?: ""
                    val fechaStr = doc.getString("fecha") ?: ""

                    val horasDeEsteDia = calcularDiferenciaHoras(entrada, salida)
                    sumaTotalHoras += horasDeEsteDia

                    // Mapeamos las horas al día de la semana correspondiente (Lunes=2, Viernes=6 en Calendar)
                    if (fechaStr.isNotEmpty() && horasDeEsteDia > 0f) {
                        try {
                            val fechaObj = formatFecha.parse(fechaStr)
                            if (fechaObj != null) {
                                sdfCal.time = fechaObj
                                val diaSemana = sdfCal.get(Calendar.DAY_OF_WEEK)
                                val indexDia = diaSemana - Calendar.MONDAY // Lunes será index 0
                                if (indexDia in 0..4) {
                                    horasPorDiaSemana[indexDia] += horasDeEsteDia
                                }
                            }
                        } catch (e: Exception) {}
                    }
                }

                totalHorasTrabajadas = sumaTotalHoras
                asistenciasATiempo = aTiempo
                tardanzas = tarde
                listaJornadasReal = listaTmp.sortedByDescending { it["fecha"].toString() }
                cargando = false
            }
            .addOnFailureListener { cargando = false }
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
                    // 🗑️ BOTÓN PARA ELIMINAR / DESPEDIDAS
                    IconButton(onClick = {
                        cargando = true
                        db.collection("usuarios").document(idEmpleado).delete()
                            .addOnSuccessListener {
                                Toast.makeText(context, "Empleado dado de baja del sistema", Toast.LENGTH_LONG).show()
                                onVolver()
                            }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Eliminar Empleado", tint = Color(0xFFF44336))
                    }
                }
            )
        }
    ) { paddingValues ->
        if (cargando) {
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(paddingValues).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item {
                    Text("Resumen de Cobro Diario", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Total horas acumuladas en la semana: ${String.format(Locale.US, "%.1f", totalHorasTrabajadas)} hrs",
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                // 🟢 GRÁFICO 1: TORTA DE PUNTUALIDAD REAL
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Puntualidad vs Tardanzas", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(16.dp))

                            val totalFichajes = asistenciasATiempo + tardanzas
                            val anguloTardanza = if (totalFichajes > 0) (tardanzas / totalFichajes) * 360f else 0f
                            val anguloPuntual = 360f - anguloTardanza

                            Canvas(modifier = Modifier.size(120.dp)) {
                                if (totalFichajes == 0f) {
                                    drawCircle(color = Color.LightGray, style = Stroke(width = 24f))
                                } else {
                                    drawArc(
                                        color = Color(0xFF4CAF50), startAngle = 0f, sweepAngle = anguloPuntual,
                                        useCenter = false, style = Stroke(width = 28f)
                                    )
                                    drawArc(
                                        color = Color(0xFFF44336), startAngle = anguloPuntual, sweepAngle = anguloTardanza,
                                        useCenter = false, style = Stroke(width = 28f)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Text("🟩 A tiempo: ${asistenciasATiempo.toInt()}", style = MaterialTheme.typography.bodySmall)
                                Text("🟥 Tardanzas: ${tardanzas.toInt()}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // 🔵 GRÁFICO 2: BARRAS REALES CON ESCALA AUTOMÁTICA
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Horas Trabajadas Reales (Lun - Vie)", style = MaterialTheme.typography.titleSmall)
                            Spacer(modifier = Modifier.height(20.dp))

                            Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                                val anchoBarra = 32.dp.toPx()
                                val espacio = (size.width - (anchoBarra * 5)) / 6
                                val escalaMaxHoras = 12f // La jornada de tope máximo visual de 12 horas

                                for (i in 0 until 5) {
// El alto de la barra se calcula con sus horas registradas en la nube
                                    val alturaBarra = (horasPorDiaSemana[i] / escalaMaxHoras) * size.height
                                    val x = espacio + i * (anchoBarra + espacio)
                                    val y = size.height - alturaBarra
                                    drawRect(
                                        color = Color(0xFF2196F3),
                                        topLeft = Offset(x, y),
                                        size = Size(anchoBarra, alturaBarra)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                val diasEtiqueta = arrayOf("Lun", "Mar", "Mié", "Jue", "Vie")
                                for (i in 0 until 5) {
                                    Text(
                                        text = "${diasEtiqueta[i]}\n${String.format(Locale.US, "%.1f", horasPorDiaSemana[i])}h",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.Gray
                                    )
                                }
                            }
                        }
                    }
                }
// 📅 SECCIÓN 3: LOG DIARIO INDIVIDUAL CON CÁLCULO DE PAGO
                item {
                    Text("Historial Diario de Horas", style = MaterialTheme.typography.titleSmall)
                }
                items(listaJornadasReal) { jornada ->
                    val fecha = jornada["fecha"]?.toString() ?: ""
                    val entrada = jornada["hora_entrada"]?.toString() ?: ""
                    val salida = jornada["hora_salida"]?.toString() ?: ""
                    val estatus = jornada["estatus"]?.toString() ?: "A tiempo"
                    val horasHoy = calcularDiferenciaHoras(entrada, salida)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = "📅 $fecha", style = MaterialTheme.typography.bodyMedium)
                                Text(text = estatus, color = if (estatus == "Tardanza") Color(0xFFFF9800) else Color(0xFF4CAF50), style = MaterialTheme.typography.bodyMedium)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = "📥 In: $entrada | 📤 Out: ${salida.ifEmpty { "En curso" }}", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                Text(
                                    text = "Trabajado: ${String.format(Locale.US, "%.2f", horasHoy)} hrs",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}