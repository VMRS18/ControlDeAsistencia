package com.example.controldeasistencia

/**
 * Contratos de acceso a datos. La interfaz de usuario y los ViewModel dependen de estas
 * interfaces y no de Firebase, lo que permite probarlos con implementaciones falsas.
 */
interface AsistenciaRepository {
    fun obtenerConfiguracionOficina(onResult: (Result<ConfigOficina>) -> Unit)
    /** Jornada sin hora de salida del empleado, sin filtrar por fecha (cubre turnos que cruzan la medianoche). */
    fun buscarJornadaAbierta(empleadoId: String, onResult: (Result<Jornada?>) -> Unit)
    /** Registra la entrada con la hora del SERVIDOR y clasifica la puntualidad. */
    fun registrarEntrada(empleadoId: String, correo: String, horaOficial: String, onResult: (Result<Jornada>) -> Unit)
    /** Cierra la jornada con la hora del SERVIDOR. */
    fun registrarSalida(idJornada: String, onResult: (Result<Jornada>) -> Unit)
    fun listarJornadas(empleadoId: String, onResult: (Result<List<Jornada>>) -> Unit)
}

interface PersonalRepository {
    fun listarEmpleadosActivos(onResult: (Result<List<Empleado>>) -> Unit)
    /** Crea la cuenta sin cerrar la sesión del administrador. */
    fun registrarEmpleado(correo: String, contrasena: String, onResult: (Result<Unit>) -> Unit)
    /** Envía al empleado el correo oficial de Firebase para que defina una nueva contraseña. */
    fun enviarRestablecimientoContrasena(correo: String, onResult: (Result<Unit>) -> Unit)
    /** Baja lógica: conserva el historial de jornadas y bloquea el acceso. */
    fun darDeBaja(idEmpleado: String, onResult: (Result<Unit>) -> Unit)
}

interface ProveedorUbicacion {
    fun tienePermiso(): Boolean
    fun obtenerUbicacion(onResult: (LecturaGps?) -> Unit)
    fun distanciaMetros(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float
}
