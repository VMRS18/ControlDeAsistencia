package com.example.controldeasistencia

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AuthManager {
    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // Registrar nuevos empleados/admins
    fun registrarUsuario(email: String, pass: String, rol: String, onResult: (Boolean) -> Unit) {
        auth.createUserWithEmailAndPassword(email, pass)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    val datosUsuario = mapOf(
                        "correo" to email,
                        "rol" to rol
                    )
                    db.collection("usuarios").document(uid).set(datosUsuario)
                        .addOnSuccessListener { onResult(true) }
                        .addOnFailureListener { onResult(false) }
                } else {
                    onResult(false)
                }
            }
    }

    // Iniciar sesión y obtener el rol para saber qué pantalla mostrar
    fun iniciarSesion(email: String, pass: String, onResult: (String?) -> Unit) {
        auth.signInWithEmailAndPassword(email, pass)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""
                    db.collection("usuarios").document(uid).get()
                        .addOnSuccessListener { document ->
                            val rol = document.getString("rol")
                            onResult(rol)
                        }
                        .addOnFailureListener { onResult(null) }
                } else {
                    onResult(null)
                }
            }
    }
}
