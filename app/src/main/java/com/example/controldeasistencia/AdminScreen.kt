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
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    authManager: AuthManager,
    onCerrarSesion: () -> Unit,
    onEmpleadoSeleccionado: (String, String) -> Unit
) {
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val context = LocalContext.current

    var listaEmpleados by remember { mutableStateOf<List<Map<String, Any>>>(emptyList()) }
    var cargando by remember { mutableStateOf(true) }

    // Estados para Gestión (Creación / Modificación)
    var nuevoCorreo by remember { mutableStateOf("") }
    var nuevaContrasena by remember { mutableStateOf("") }
    var idEmpleadoAEditar by remember { mutableStateOf("") }
    var modoEdicion by remember { mutableStateOf(false) }
    var procesandoAccion by remember { mutableStateOf(false) }

    fun cargarEmpleados() {
        cargando = true
        db.collection("usuarios").whereEqualTo("rol", "empleado").get()
            .addOnSuccessListener { documentos ->
                val lista = mutableListOf<Map<String, Any>>()
                for (doc in documentos) {
                    val data = doc.data.toMutableMap()
                    data["id"] = doc.id
                    lista.add(data)
                }
                listaEmpleados = lista
                cargando = false
            }
    }

    LaunchedEffect(Unit) {
        cargarEmpleados()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Gestión Empresarial") },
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
        Column(modifier = Modifier.fillMaxSize().padding(paddingValues).padding(20.dp)) {

            // 📑 FORMULARIO DINÁMICO (CREAR O EDITAR CREDENCIALES)
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = if (modoEdicion) "✏️ Editar Credenciales" else "➕ Alta de Personal",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(value = nuevoCorreo, onValueChange = { nuevoCorreo = it }, label = { Text("Correo Electrónico") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(value = nuevaContrasena, onValueChange = { nuevaContrasena = it }, label = { Text(if (modoEdicion) "Nueva Contraseña (Opcional)" else "Contraseña Inicial") }, modifier = Modifier.fillMaxWidth())
                    Spacer(modifier = Modifier.height(10.dp))

                    if (procesandoAccion) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (nuevoCorreo.isEmpty()) return@Button
                                    procesandoAccion = true

                                    if (modoEdicion) {
                                        // MODIFICAR CORREO EN FIRESTORE
                                        val mapaActualizar = mutableMapOf<String, Any>("correo" to nuevoCorreo)
                                        db.collection("usuarios").document(idEmpleadoAEditar).update(mapaActualizar)
                                            .addOnSuccessListener {
                                                Toast.makeText(context, "Información actualizada", Toast.LENGTH_SHORT).show()
                                                nuevoCorreo = ""
                                                nuevaContrasena = ""
                                                modoEdicion = false
                                                idEmpleadoAEditar = ""
                                                procesandoAccion = false
                                                cargarEmpleados()
                                            }
                                    } else {
                                        // CREAR COMPLETAMENTE NUEVO EMPLEADO
                                        if (nuevaContrasena.isEmpty()) { procesandoAccion = false; return@Button }
                                        authManager.registrarUsuario(nuevoCorreo, nuevaContrasena, "empleado") { exito ->
                                            procesandoAccion = false
                                            if (exito) {
                                                nuevoCorreo = ""
                                                nuevaContrasena = ""
                                                cargarEmpleados()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(if (modoEdicion) "Actualizar" else "Registrar")
                            }

                            if (modoEdicion) {
                                OutlinedButton(onClick = {
                                    modoEdicion = false
                                    nuevoCorreo = ""
                                    nuevaContrasena = ""
                                    idEmpleadoAEditar = ""
                                }) { Text("Cancelar") }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(text = "Nómina de Personal", style = MaterialTheme.typography.titleSmall, color = Color.Gray)
            Spacer(modifier = Modifier.height(8.dp))

            if (cargando) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(listaEmpleados) { empleado ->
                        val correo = empleado["correo"]?.toString() ?: ""
                        val idDoc = empleado["id"]?.toString() ?: ""

                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f).clickable { onEmpleadoSeleccionado(idDoc, correo) }) {
                                    Text(text = correo.substringBefore("@").replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.titleMedium)
                                    Text(text = correo, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                                }

                                // Botón rápido para jalar datos al editor de arriba
                                TextButton(onClick = {
                                    idEmpleadoAEditar = idDoc
                                    nuevoCorreo = correo
                                    nuevaContrasena = ""
                                    modoEdicion = true
                                }) {
                                    Text("Editar ⚙️", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}