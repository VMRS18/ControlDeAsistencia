package com.example.controldeasistencia

import android.Manifest
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {

    private val authManager = AuthManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var pantallaActual by remember { mutableStateOf("login") }
            var correoUsuario by remember { mutableStateOf("") }
            var idEmpleadoSeleccionado by remember { mutableStateOf("") }
            var correoEmpleadoSeleccionado by remember { mutableStateOf("") }

            // 🔥 SOLUCIÓN EN COMPOSE: Lanzador automático para solicitar los permisos de ubicación
            val solicitarPermisosLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { permisos ->
                val gpsPrecisoConcedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
                val gpsAproximadoConcedido = permisos[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

                if (!gpsPrecisoConcedido && !gpsAproximadoConcedido) {
                    Toast.makeText(
                        this@MainActivity,
                        "La app necesita permisos de GPS para validar tu asistencia.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            // Ejecutamos la petición de permisos inmediatamente al abrir la aplicación
            LaunchedEffect(Unit) {
                solicitarPermisosLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }

            // Enrutador de pantallas por Roles
            when (pantallaActual) {
                "login" -> {
                    LoginScreen(
                        authManager = authManager,
                        onLoginSuccess = { rol, email ->
                            correoUsuario = email
                            pantallaActual = rol
                        },
                        onContext = { mensaje ->
                            Toast.makeText(this@MainActivity, mensaje, Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                "empleado" -> {
                    EmpleadoScreen(
                        correoUsuario = correoUsuario,
                        onCerrarSesion = { pantallaActual = "login" }
                    )
                }
                "admin" -> {
                    AdminScreen(
                        authManager = authManager,
                        onCerrarSesion = { pantallaActual = "login" },
                        onEmpleadoSeleccionado = { idEmpleado, correoEmpleado ->
                            idEmpleadoSeleccionado = idEmpleado
                            correoEmpleadoSeleccionado = correoEmpleado
                            pantallaActual = "detalle_graficos"
                        }
                    )
                }
                "detalle_graficos" -> {
                    DetalleEmpleadoScreen(
                        idEmpleado = idEmpleadoSeleccionado,
                        correoEmpleado = correoEmpleadoSeleccionado,
                        onVolver = { pantallaActual = "admin" }
                    )
                }
            }
        }
    }
}
