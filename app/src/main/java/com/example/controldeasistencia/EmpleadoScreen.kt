package com.example.controldeasistencia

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
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmpleadoScreen(
    correoUsuario: String,
    uid: String,
    onCerrarSesion: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val vm: EmpleadoViewModel = viewModel(key = "empleado_$uid") {
        EmpleadoViewModel(FirestoreAsistenciaRepository(), LocationManager(context), uid, correoUsuario)
    }
    LaunchedEffect(Unit) { vm.iniciar() }
    val color = colorDeMensaje(vm.tipoMensaje)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Asistencia Móvil") },
                actions = {
                    IconButton(onClick = onCerrarSesion) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Salir", tint = RojoError)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier.fillMaxSize().padding(paddingValues).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = "Trabajador: $correoUsuario", color = Color.Gray, modifier = Modifier.padding(bottom = 24.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.12f)),
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                Text(text = vm.mensaje, color = color, modifier = Modifier.padding(16.dp))
            }
            if (vm.procesando) {
                CircularProgressIndicator(modifier = Modifier.padding(8.dp))
            } else {
                Button(
                    onClick = { vm.alPulsarBotonPrincipal() },
                    enabled = vm.datosCargados,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (vm.estaTrabajando) RojoError else Color(0xFF2196F3)
                    ),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Text(text = if (vm.estaTrabajando) "Finalizar Jornada" else "Iniciar Jornada")
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = "Mis jornadas registradas",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.align(Alignment.Start).padding(bottom = 8.dp)
            )
            LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(vm.historial, key = { it.id }) { jornada -> TarjetaJornada(jornada, mostrarHoras = false) }
            }
        }
    }
}
