package com.example.controldeasistencia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class AdminViewModel(private val repositorio: PersonalRepository) : ViewModel() {

    var empleados by mutableStateOf<List<Empleado>>(emptyList()); private set
    var cargando by mutableStateOf(true); private set
    var procesando by mutableStateOf(false); private set
    var correo by mutableStateOf("")
    var contrasena by mutableStateOf("")
    var empleadoEnEdicion by mutableStateOf<Empleado?>(null); private set
    var mensaje by mutableStateOf<String?>(null); private set

    val modoEdicion: Boolean get() = empleadoEnEdicion != null

    fun cargarEmpleados() {
        cargando = true
        repositorio.listarEmpleadosActivos { r ->
            cargando = false
            r.onSuccess { empleados = it }
                .onFailure { mensaje = "No se pudo cargar la nómina. Revisa tu conexión." }
        }
    }

    fun registrar() {
        if (procesando) return
        if (!AsistenciaReglas.esCorreoValido(correo)) { mensaje = "Ingresa un correo válido."; return }
        if (!AsistenciaReglas.esContrasenaValida(contrasena)) { mensaje = "La contraseña debe tener al menos 6 caracteres."; return }
        procesando = true
        repositorio.registrarEmpleado(correo, contrasena) { r ->
            procesando = false
            r.onSuccess {
                mensaje = "Empleado registrado."
                limpiarFormulario()
                cargarEmpleados()
            }.onFailure { mensaje = "No se pudo registrar: ${it.message ?: "error desconocido"}" }
        }
    }

    fun editar(empleado: Empleado) {
        empleadoEnEdicion = empleado
        correo = empleado.correo
        contrasena = ""
    }

    /**
     * Antes la edición solo cambiaba el correo en Firestore y descartaba la contraseña.
     * Ahora el cambio de credenciales se hace en Firebase Authentication mediante su flujo oficial
     * de restablecimiento, sin desalinear el perfil (corrige DEF-02 de edición).
     */
    fun enviarRestablecimiento() {
        val e = empleadoEnEdicion ?: return
        if (procesando) return
        procesando = true
        repositorio.enviarRestablecimientoContrasena(e.correo) { r ->
            procesando = false
            r.onSuccess {
                mensaje = "Se envió a ${e.correo} el enlace para definir una nueva contraseña."
                limpiarFormulario()
            }.onFailure { mensaje = "No se pudo enviar el enlace: ${it.message ?: "error desconocido"}" }
        }
    }

    fun cancelarEdicion() = limpiarFormulario()

    fun mensajeMostrado() { mensaje = null }

    private fun limpiarFormulario() {
        empleadoEnEdicion = null
        correo = ""
        contrasena = ""
    }
}

class DetalleEmpleadoViewModel(
    private val asistencia: AsistenciaRepository,
    private val personal: PersonalRepository,
    private val idEmpleado: String
) : ViewModel() {

    var cargando by mutableStateOf(true); private set
    var jornadas by mutableStateOf<List<Jornada>>(emptyList()); private set
    var resumen by mutableStateOf(ResumenSemanal(0f, List(5) { 0f }, 0, 0)); private set
    var error by mutableStateOf<String?>(null); private set
    var dadoDeBaja by mutableStateOf(false); private set

    fun cargar(hoy: java.util.Date = java.util.Date()) {
        cargando = true
        asistencia.listarJornadas(idEmpleado) { r ->
            cargando = false
            r.onSuccess {
                jornadas = it
                resumen = AsistenciaReglas.resumenSemanal(it, hoy)
            }.onFailure { error = "No se pudo cargar el historial." }
        }
    }

    /** Baja lógica: el historial de jornadas se conserva para la planilla (corrige DEF-03). */
    fun darDeBaja() {
        cargando = true
        personal.darDeBaja(idEmpleado) { r ->
            cargando = false
            r.onSuccess { dadoDeBaja = true }
                .onFailure { error = "No se pudo dar de baja al empleado." }
        }
    }
}
