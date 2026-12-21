package com.example.controldeasistencia

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source

class FirestoreAsistenciaRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : AsistenciaRepository {

    override fun obtenerConfiguracionOficina(onResult: (Result<ConfigOficina>) -> Unit) {
        db.collection("empresa").document("oficina_central").get()
            .addOnSuccessListener { doc ->
                if (doc != null && doc.exists()) {
                    onResult(Result.success(ConfigOficina(
                        latitud = doc.getDouble("latitud") ?: 0.0,
                        longitud = doc.getDouble("longitud") ?: 0.0,
                        radioMetros = (doc.getDouble("radio_metros") ?: 50.0).toFloat(),
                        horaEntradaOficial = doc.getString("hora_entrada_oficial") ?: "08:00"
                    )))
                } else {
                    onResult(Result.failure(IllegalStateException("Oficina no configurada en la nube.")))
                }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    override fun buscarJornadaAbierta(empleadoId: String, onResult: (Result<Jornada?>) -> Unit) {
        db.collection("jornadas")
            .whereEqualTo("empleado_id", empleadoId)
            .whereEqualTo("hora_salida", "")
            .get()
            .addOnSuccessListener { docs ->
                val abierta = docs.documents
                    .map { Jornada.desdeMapa(it.id, it.data ?: emptyMap()) }
                    .filter { it.horaEntrada.isNotBlank() }
                    .maxByOrNull { it.fecha + it.horaEntrada }
                onResult(Result.success(abierta))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    override fun registrarEntrada(
        empleadoId: String, correo: String, horaOficial: String,
        onResult: (Result<Jornada>) -> Unit
    ) {
        val ref = db.collection("jornadas").document()
        val inicial = mapOf(
            "empleado_id" to empleadoId,
            "correo" to correo,
            "hora_entrada" to "",
            "hora_salida" to "",
            "ts_entrada" to FieldValue.serverTimestamp()
        )
        ref.set(inicial)
            .addOnSuccessListener {
                // Se relee desde el servidor para obtener la marca de tiempo oficial (no la del teléfono).
                ref.get(Source.SERVER)
                    .addOnSuccessListener { doc ->
                        val ts = doc.getTimestamp("ts_entrada")?.toDate()
                        if (ts == null) {
                            onResult(Result.failure(IllegalStateException("No se obtuvo la hora del servidor.")))
                            return@addOnSuccessListener
                        }
                        val fecha = AsistenciaReglas.formato("yyyy-MM-dd").format(ts)
                        val hora = AsistenciaReglas.formato("HH:mm").format(ts)
                        val estatus = AsistenciaReglas.clasificarPuntualidad(hora, horaOficial)
                        ref.update(mapOf("fecha" to fecha, "hora_entrada" to hora, "estatus" to estatus))
                            .addOnSuccessListener {
                                onResult(Result.success(Jornada(ref.id, empleadoId, correo, fecha, hora, "", "", estatus)))
                            }
                            .addOnFailureListener { onResult(Result.failure(it)) }
                    }
                    .addOnFailureListener { onResult(Result.failure(it)) }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    override fun registrarSalida(idJornada: String, onResult: (Result<Jornada>) -> Unit) {
        val ref = db.collection("jornadas").document(idJornada)
        ref.update("ts_salida", FieldValue.serverTimestamp())
            .addOnSuccessListener {
                ref.get(Source.SERVER)
                    .addOnSuccessListener { doc ->
                        val ts = doc.getTimestamp("ts_salida")?.toDate()
                        if (ts == null) {
                            onResult(Result.failure(IllegalStateException("No se obtuvo la hora del servidor.")))
                            return@addOnSuccessListener
                        }
                        val fechaSalida = AsistenciaReglas.formato("yyyy-MM-dd").format(ts)
                        val horaSalida = AsistenciaReglas.formato("HH:mm").format(ts)
                        ref.update(mapOf("hora_salida" to horaSalida, "fecha_salida" to fechaSalida))
                            .addOnSuccessListener {
                                onResult(Result.success(aJornada(doc).copy(horaSalida = horaSalida, fechaSalida = fechaSalida)))
                            }
                            .addOnFailureListener { onResult(Result.failure(it)) }
                    }
                    .addOnFailureListener { onResult(Result.failure(it)) }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    override fun listarJornadas(empleadoId: String, onResult: (Result<List<Jornada>>) -> Unit) {
        db.collection("jornadas").whereEqualTo("empleado_id", empleadoId).get()
            .addOnSuccessListener { docs ->
                onResult(Result.success(docs.documents.map { aJornada(it) }.sortedByDescending { it.fecha + it.horaEntrada }))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private fun aJornada(doc: DocumentSnapshot) = Jornada.desdeMapa(doc.id, doc.data ?: emptyMap())
}

class FirestorePersonalRepository(
    private val context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) : PersonalRepository {

    override fun listarEmpleadosActivos(onResult: (Result<List<Empleado>>) -> Unit) {
        db.collection("usuarios").whereEqualTo("rol", "empleado").get()
            .addOnSuccessListener { docs ->
                val lista = docs.documents
                    .map { Empleado(it.id, it.getString("correo") ?: "", it.getBoolean("activo") != false) }
                    .filter { it.activo }
                    .sortedBy { it.correo }
                onResult(Result.success(lista))
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    /**
     * Se usa una segunda instancia de FirebaseApp: así createUserWithEmailAndPassword inicia
     * sesión en esa instancia y no reemplaza la sesión del administrador (corrige DEF-02).
     */
    override fun registrarEmpleado(correo: String, contrasena: String, onResult: (Result<Unit>) -> Unit) {
        val appSecundaria = FirebaseApp.getApps(context).firstOrNull { it.name == APP_SECUNDARIA }
            ?: FirebaseApp.initializeApp(context, FirebaseApp.getInstance().options, APP_SECUNDARIA)
        val authSecundaria = FirebaseAuth.getInstance(appSecundaria)
        authSecundaria.createUserWithEmailAndPassword(correo.trim(), contrasena)
            .addOnSuccessListener { resultado ->
                val uid = resultado.user?.uid
                if (uid == null) {
                    onResult(Result.failure(IllegalStateException("No se obtuvo el identificador del usuario.")))
                    return@addOnSuccessListener
                }
                val perfil = mapOf("correo" to correo.trim(), "rol" to "empleado", "activo" to true)
                // El perfil lo escribe la propia cuenta nueva (mismas reglas que la versión original).
                FirebaseFirestore.getInstance(appSecundaria).collection("usuarios").document(uid).set(perfil)
                    .addOnSuccessListener { authSecundaria.signOut(); onResult(Result.success(Unit)) }
                    .addOnFailureListener { authSecundaria.signOut(); onResult(Result.failure(it)) }
            }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    override fun enviarRestablecimientoContrasena(correo: String, onResult: (Result<Unit>) -> Unit) {
        FirebaseAuth.getInstance().sendPasswordResetEmail(correo.trim())
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    override fun darDeBaja(idEmpleado: String, onResult: (Result<Unit>) -> Unit) {
        db.collection("usuarios").document(idEmpleado)
            .update(mapOf("activo" to false, "fecha_baja" to FieldValue.serverTimestamp()))
            .addOnSuccessListener { onResult(Result.success(Unit)) }
            .addOnFailureListener { onResult(Result.failure(it)) }
    }

    private companion object {
        const val APP_SECUNDARIA = "gestion_personal"
    }
}
