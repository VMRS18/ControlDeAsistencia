package com.example.controldeasistencia

import android.widget.Toast
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    onCerrarSesion: () -> Unit,
    onEmpleadoSeleccionado: (String, String) -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val vm: AdminViewModel = viewModel { AdminViewModel(FirestorePersonalRepository(appContext)) }

    LaunchedEffect(Unit) { vm.cargarEmpleados() }
    LaunchedEffect(vm.mensaje) {
        vm.mensaje?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            vm.mensajeMostrado()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gestión Empresarial") },
                actions = {
                    IconButton(onClick = onCerrarSesion) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = "Salir", tint = RojoError)
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues).padding(20.dp)) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (vm.modoEdicion) "Editar credenciales" else "Alta de personal",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = vm.correo,
                        onValueChange = { vm.correo = it },
                        label = { Text("Correo electrónico") },
                        readOnly = vm.modoEdicion,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (vm.modoEdicion) {
                        Text(
                            text = "Por seguridad, la nueva contraseña la define el propio empleado con el enlace que recibirá en su correo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    } else {
                        OutlinedTextField(
                            value = vm.contrasena,
                            onValueChange = { vm.contrasena = it },
                            label = { Text("Contraseña inicial (mín. 6)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    if (vm.procesando) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { if (vm.modoEdicion) vm.enviarRestablecimiento() else vm.registrar() },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (vm.modoEdicion) "Enviar enlace" else "Registrar")
                            }
                            if (vm.modoEdicion) {
                                OutlinedButton(onClick = { vm.cancelarEdicion() }) { Text("Cancelar") }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(text = "Nómina de personal", style = MaterialTheme.typography.titleSmall, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))

            if (vm.cargando) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(vm.empleados, key = { it.id }) { empleado ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f)
                                        .clickable { onEmpleadoSeleccionado(empleado.id, empleado.correo) }
                                ) {
                                    Text(
                                        text = empleado.correo.substringBefore("@").replaceFirstChar { it.uppercase() },
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(text = empleado.correo, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }
                                TextButton(onClick = { vm.editar(empleado) }) {
                                    Text("Editar", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
