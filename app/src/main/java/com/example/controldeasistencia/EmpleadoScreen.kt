package com.example.controldeasistencia

import android.location.Location
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmpleadoScreen(correoUsuario: String, onCerrarSesion: () -> Unit) {
    val context = LocalContext.current
    val locationManager = remember { LocationManager(context) }
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val uid = auth.currentUser?.uid ?: ""

    // Estados reactivos de la UI
    var estaTrabajando by remember { mutableStateOf(false) }
    var mensajeEstado by remember { mutableStateOf("Sincronizando estado con el servidor...") }
    var colorEstado by remember { mutableStateOf(Color.Gray) }

    // Configuración geográfica bajada de Firebase
    var latOficina by remember { mutableStateOf(0.0) }
    var lonOficina by remember { mutableStateOf(0.0) }
    var radioOficina by remember { mutableStateOf(50f) }
    var horaEntradaOficial by remember { mutableStateOf("08:00") }
    var datosCargados by remember { mutableStateOf(false) }

    // Puntero persistente de la jornada activa
    var idJornadaActual by remember { mutableStateOf("") }
    var historialAsistencias by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }

    // Descarga el historial general de días del trabajador
    fun cargarHistorial() {
        db.collection("jornadas")
            .whereEqualTo("empleado_id", uid)
            .get()
            .addOnSuccessListener { documentos ->
                val lista = mutableListOf<Map<String, Any>>()
                for (doc in documentos) {
                    lista.add(doc.data)
                }
                historialAsistencias = lista.sortedByDescending { it["fecha"].toString() }
            }
    }

    // 🔥 EL NÚCLEO DE LA PERSISTENCIA: Busca si el empleado dejó una jornada abierta en la nube
    fun verificarJornadaActivaServidor() {
        val sdfFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val fechaHoy = sdfFecha.format(Date())

        db.collection("jornadas")
            .whereEqualTo("empleado_id", uid)
            .whereEqualTo("fecha", fechaHoy)
            .whereEqualTo("hora_salida", "") // Si la salida está vacía, sigue chambeando
            .get()
            .addOnSuccessListener { documentos ->
                if (!documentos.isEmpty) {
                    // ¡Encontró una jornada abierta! Recuperamos el estado sin importar que cerrara la app
                    val documentoActivo = documentos.documents[0]
                    idJornadaActual = documentoActivo.id
                    estaTrabajando = true
                    mensajeEstado = "Jornada Activa - Trabajando (Iniciado a las ${documentoActivo.getString("hora_entrada")})"
                    colorEstado = if (documentoActivo.getString("estatus") == "Tardanza") Color(0xFFFF9800) else Color(0xFF4CAF50)
                } else {
                    // No hay jornadas abiertas hoy, el botón inicia en limpio
                    estaTrabajando = false
                    mensajeEstado = "Listo para iniciar jornada"
                    colorEstado = Color.Gray
                }
            }
            .addOnFailureListener {
                mensajeEstado = "Listo para iniciar jornada"
                colorEstado = Color.Gray
            }
    }

    // Disparador inicial al abrir la pantalla
    LaunchedEffect(Unit) {
        cargarHistorial()

        // 1. Descargamos los perímetros de la oficina central en Ilo
        db.collection("empresa").document("oficina_central").get()
            .addOnSuccessListener { document ->
                if (document != null && document.exists()) {
                    latOficina = document.getDouble("latitud") ?: 0.0
                    lonOficina = document.getDouble("longitud") ?: 0.0
                    radioOficina = (document.getDouble("radio_metros") ?: 50.0).toFloat()
                    horaEntradaOficial = document.getString("hora_entrada_oficial") ?: "08:00"
                    datosCargados = true

                    // 2. Inmediatamente después, sincronizamos el estado del botón con la nube
                    verificarJornadaActivaServidor()
                } else {
                    mensajeEstado = "Error: Oficina no configurada en la nube."
                    colorEstado = Color(0xFFFF9800)
                }
            }
            .addOnFailureListener {
                mensajeEstado = "Error de conexión con el servidor empresarial."
                colorEstado = Color.Red
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Asistencia Móvil") },
                actions = {
                    IconButton(onClick = {
                        auth.signOut()
                        onCerrarSesion()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Salir", tint = Color.Red)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Trabajador: $correoUsuario", color = Color.Gray, modifier = Modifier.padding(bottom = 24.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = colorEstado.copy(alpha = 0.12f)),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                Text(text = mensajeEstado, color = colorEstado, modifier = Modifier.padding(16.dp))
            }

            Button(
                onClick = {
                    val sdfFecha = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
                    val sdfHora = SimpleDateFormat("HH:mm", Locale.getDefault())
                    val fechaHoy = sdfFecha.format(Date())
                    val horaActualStr = sdfHora.format(Date())

                    if (!estaTrabajando) {
                        // REQUISITO: Verificar el GPS del celular
                        locationManager.obtenerUbicacionActual { ubicacion: Location? ->
                            if (ubicacion != null) {
                                val enLaChamba = locationManager.estaEnElTrabajo(
                                    latActual = ubicacion.latitude, lonActual = ubicacion.longitude,
                                    latTrabajo = latOficina, lonTrabajo = lonOficina, radioPermitidoMetros = radioOficina
                                )

                                if (enLaChamba) {
                                    val estatusFinal = if (horaActualStr > horaEntradaOficial) "Tardanza" else "A tiempo"
                                    val nuevaJornadaId = db.collection("jornadas").document().id

                                    val datosJornada = mapOf(
                                        "empleado_id" to uid,
                                        "correo" to correoUsuario,
                                        "fecha" to fechaHoy,
                                        "hora_entrada" to horaActualStr,
                                        "hora_salida" to "",
                                        "estatus" to estatusFinal
                                    )

                                    db.collection("jornadas").document(nuevaJornadaId).set(datosJornada)
                                        .addOnSuccessListener {
                                            idJornadaActual = nuevaJornadaId
                                            estaTrabajando = true
                                            mensajeEstado = "Jornada Activa ($estatusFinal)"
                                            colorEstado = if (estatusFinal == "Tardanza") Color(0xFFFF9800) else Color(0xFF4CAF50)
                                            cargarHistorial()
                                        }
                                } else {
                                    mensajeEstado = "¡No estás en la chamba aún!"
                                    colorEstado = Color.Red
                                }
                            } else {
                                mensajeEstado = "Señal de GPS nula. Reintenta al aire libre."
                                colorEstado = Color(0xFFFF9800)
                            }
                        }
                    } else {
                        // FINALIZAR JORNADA: Se ejecuta al volver, recuperando el idJornadaActual del servidor
                        if (idJornadaActual.isNotEmpty()) {
                            db.collection("jornadas").document(idJornadaActual)
                                .update("hora_salida", horaActualStr)
                                .addOnSuccessListener {
                                    estaTrabajando = false
                                    idJornadaActual = ""
                                    mensajeEstado = "Jornada Finalizada con éxito"
                                    colorEstado = Color.Gray
                                    cargarHistorial()
                                }
                        }
                    }
                },
                enabled = datosCargados,
                colors = ButtonDefaults.buttonColors(containerColor = if (estaTrabajando) Color(0xFFF44336) else Color(0xFF2196F3)),
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) {
                Text(text = if (estaTrabajando) "Finalizar Jornada" else "Iniciar Jornada")
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(text = "Mis Jornadas Registradas", style = MaterialTheme.typography.titleMedium, modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(historialAsistencias) { jornada ->
                    val fecha = jornada["fecha"]?.toString() ?: ""
                    val entrada = jornada["hora_entrada"]?.toString() ?: ""
                    val salida = jornada["hora_salida"]?.toString() ?: "En curso..."
                    val estatus = jornada["estatus"]?.toString() ?: "Asistió"
                    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(text = "📅 $fecha", style = MaterialTheme.typography.bodyLarge)
                                Text(text = estatus, color = if (estatus == "Tardanza") Color(0xFFFF9800) else Color(0xFF4CAF50))
                            }
                            Text(text = "📥 Entrada: $entrada | 📤 Salida: $salida", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}