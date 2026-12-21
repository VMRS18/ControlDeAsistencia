package com.example.controldeasistencia

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

@Composable
fun LoginScreen(
    authManager: AuthManager,
    onLoginSuccess: (destino: String, email: String) -> Unit,
    onContext: (String) -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Control de Asistencia",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 24.dp)
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Correo electrónico") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(24.dp))
        if (isLoading) {
            CircularProgressIndicator()
        } else {
            Button(
                onClick = {
                    if (!AsistenciaReglas.esCorreoValido(email) || password.isEmpty()) {
                        onContext("Ingresa un correo válido y tu contraseña.")
                        return@Button
                    }
                    isLoading = true
                    authManager.iniciarSesion(email, password) { resultado ->
                        isLoading = false
                        when (resultado) {
                            is ResultadoLogin.Exito -> onLoginSuccess(resultado.destino, email.trim())
                            ResultadoLogin.CuentaInactiva -> onContext("Tu cuenta fue dada de baja. Consulta con administración.")
                            ResultadoLogin.SinRol -> onContext("Tu cuenta no tiene un rol asignado.")
                            ResultadoLogin.ErrorDeConexion -> onContext("No se pudo conectar con el servidor.")
                            ResultadoLogin.CredencialesInvalidas -> onContext("Correo o contraseña incorrectos.")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Iniciar sesión")
            }
        }
    }
}
