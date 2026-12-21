package com.example.controldeasistencia

import android.Manifest
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable

class MainActivity : ComponentActivity() {

    private val authManager = AuthManager()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // rememberSaveable: la navegación sobrevive a la rotación de pantalla (antes volvía al login).
            var pantallaActual by rememberSaveable { mutableStateOf("login") }
            var correoUsuario by rememberSaveable { mutableStateOf("") }
            var idEmpleadoSeleccionado by rememberSaveable { mutableStateOf("") }
            var correoEmpleadoSeleccionado by rememberSaveable { mutableStateOf("") }

            val solicitarPermisosLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { permisos ->
                val concedido = permisos[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                    permisos[Manifest.permission.ACCESS_COARSE_LOCATION] == true
                if (!concedido) {
                    Toast.makeText(this@MainActivity, "La app necesita permiso de ubicación para validar tu asistencia.", Toast.LENGTH_LONG).show()
                }
            }
            LaunchedEffect(Unit) {
                solicitarPermisosLauncher.launch(
                    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                )
            }

            val cerrarSesion = {
                authManager.cerrarSesion()
                pantallaActual = "login"
            }

            when (pantallaActual) {
                "empleado" -> EmpleadoScreen(
                    correoUsuario = correoUsuario,
                    uid = authManager.uidActual(),
                    onCerrarSesion = cerrarSesion
                )
                "admin" -> AdminScreen(
                    onCerrarSesion = cerrarSesion,
                    onEmpleadoSeleccionado = { id, correo ->
                        idEmpleadoSeleccionado = id
                        correoEmpleadoSeleccionado = correo
                        pantallaActual = "detalle_graficos"
                    }
                )
                "detalle_graficos" -> DetalleEmpleadoScreen(
                    idEmpleado = idEmpleadoSeleccionado,
                    correoEmpleado = correoEmpleadoSeleccionado,
                    onVolver = { pantallaActual = "admin" }
                )
                else -> LoginScreen(
                    authManager = authManager,
                    onLoginSuccess = { destino, email ->
                        correoUsuario = email
                        pantallaActual = destino
                    },
                    onContext = { Toast.makeText(this@MainActivity, it, Toast.LENGTH_SHORT).show() }
                )
            }
        }
    }
}
