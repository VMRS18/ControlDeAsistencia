package com.example.controldeasistencia

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Repositorio en memoria que imita a Firestore, incluida la hora del servidor. */
class FakeAsistenciaRepository(
    var config: ConfigOficina = ConfigOficina(-17.6394, -71.3378, 50f, "08:00"),
    var fechaServidor: String = "2026-12-15",
    var horaServidor: String = "08:12"
) : AsistenciaRepository {
    val jornadas = mutableListOf<Jornada>()
    var fallarRed = false
    private var secuencia = 0

    override fun obtenerConfiguracionOficina(onResult: (Result<ConfigOficina>) -> Unit) =
        onResult(if (fallarRed) Result.failure(RuntimeException("sin red")) else Result.success(config))

    override fun buscarJornadaAbierta(empleadoId: String, onResult: (Result<Jornada?>) -> Unit) =
        onResult(Result.success(jornadas.filter { it.empleadoId == empleadoId && it.estaAbierta }.maxByOrNull { it.fecha + it.horaEntrada }))

    override fun registrarEntrada(empleadoId: String, correo: String, horaOficial: String, onResult: (Result<Jornada>) -> Unit) {
        if (fallarRed) return onResult(Result.failure(RuntimeException("sin red")))
        val j = Jornada("j${++secuencia}", empleadoId, correo, fechaServidor, horaServidor, "", "",
            AsistenciaReglas.clasificarPuntualidad(horaServidor, horaOficial))
        jornadas += j
        onResult(Result.success(j))
    }

    override fun registrarSalida(idJornada: String, onResult: (Result<Jornada>) -> Unit) {
        val i = jornadas.indexOfFirst { it.id == idJornada }
        if (i < 0) return onResult(Result.failure(NoSuchElementException(idJornada)))
        jornadas[i] = jornadas[i].copy(horaSalida = horaServidor, fechaSalida = fechaServidor)
        onResult(Result.success(jornadas[i]))
    }

    override fun listarJornadas(empleadoId: String, onResult: (Result<List<Jornada>>) -> Unit) =
        onResult(Result.success(jornadas.filter { it.empleadoId == empleadoId }))
}

class FakePersonalRepository : PersonalRepository {
    val empleados = mutableListOf<Empleado>()
    val restablecimientosEnviados = mutableListOf<String>()
    /** Simula la sesión del cliente principal: no debe cambiar al registrar empleados. */
    var sesionActual = "admin-uid"
    var llamadasRegistro = 0

    override fun listarEmpleadosActivos(onResult: (Result<List<Empleado>>) -> Unit) =
        onResult(Result.success(empleados.filter { it.activo }))

    override fun registrarEmpleado(correo: String, contrasena: String, onResult: (Result<Unit>) -> Unit) {
        llamadasRegistro++
        empleados += Empleado("uid-${empleados.size + 1}", correo, true)
        onResult(Result.success(Unit))
    }

    override fun enviarRestablecimientoContrasena(correo: String, onResult: (Result<Unit>) -> Unit) {
        restablecimientosEnviados += correo
        onResult(Result.success(Unit))
    }

    override fun darDeBaja(idEmpleado: String, onResult: (Result<Unit>) -> Unit) {
        val i = empleados.indexOfFirst { it.id == idEmpleado }
        if (i >= 0) empleados[i] = empleados[i].copy(activo = false)
        onResult(Result.success(Unit))
    }
}

/** GPS controlable desde la prueba. La distancia usa la fórmula de Haversine. */
class FakeUbicacion(var lectura: LecturaGps?, var permiso: Boolean = true) : ProveedorUbicacion {
    var lecturasSolicitadas = 0
    override fun tienePermiso() = permiso
    override fun obtenerUbicacion(onResult: (LecturaGps?) -> Unit) { lecturasSolicitadas++; onResult(lectura) }
    override fun distanciaMetros(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1); val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return (2 * r * asin(sqrt(a))).toFloat()
    }

    companion object {
        fun enLaSede(desplazamientoLat: Double = 0.000137, simulada: Boolean = false) =
            LecturaGps(-17.6394 + desplazamientoLat, -71.3378, 8f, simulada)
    }
}
