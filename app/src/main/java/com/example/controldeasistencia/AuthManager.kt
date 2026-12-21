package com.example.controldeasistencia

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

sealed class ResultadoLogin {
    data class Exito(val destino: String) : ResultadoLogin()
    object CuentaInactiva : ResultadoLogin()
    object CredencialesInvalidas : ResultadoLogin()
    object SinRol : ResultadoLogin()
    object ErrorDeConexion : ResultadoLogin()
}

class AuthManager {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    /** Inicia sesión, lee rol y estado; bloquea cuentas dadas de baja. */
    fun iniciarSesion(email: String, pass: String, onResult: (ResultadoLogin) -> Unit) {
        auth.signInWithEmailAndPassword(email.trim(), pass)
            .addOnSuccessListener { resultado ->
                val uid = resultado.user?.uid
                if (uid == null) {
                    onResult(ResultadoLogin.CredencialesInvalidas)
                    return@addOnSuccessListener
                }
                db.collection("usuarios").document(uid).get()
                    .addOnSuccessListener { doc ->
                        val activo = doc.exists() && doc.getBoolean("activo") != false
                        val destino = AsistenciaReglas.destinoPorRol(doc.getString("rol"), activo)
                        when {
                            !activo -> { auth.signOut(); onResult(ResultadoLogin.CuentaInactiva) }
                            destino == null -> { auth.signOut(); onResult(ResultadoLogin.SinRol) }
                            else -> onResult(ResultadoLogin.Exito(destino))
                        }
                    }
                    .addOnFailureListener { auth.signOut(); onResult(ResultadoLogin.ErrorDeConexion) }
            }
            .addOnFailureListener { onResult(ResultadoLogin.CredencialesInvalidas) }
    }

    fun cerrarSesion() = auth.signOut()

    fun uidActual(): String = auth.currentUser?.uid ?: ""
}
