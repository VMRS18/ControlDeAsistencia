package com.example.controldeasistencia

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

enum class TipoMensaje { INFO, EXITO, ALERTA, ERROR }

/**
 * Lógica de la pantalla del empleado separada de la interfaz (MVVM).
 * Depende de interfaces, por lo que se prueba con repositorios falsos.
 */
class EmpleadoViewModel(
    private val repositorio: AsistenciaRepository,
    private val ubicacion: ProveedorUbicacion,
    private val empleadoId: String,
    private val correo: String
) : ViewModel() {

    var estaTrabajando by mutableStateOf(false); private set
    var procesando by mutableStateOf(false); private set
    var datosCargados by mutableStateOf(false); private set
    var mensaje by mutableStateOf("Sincronizando estado con el servidor..."); private set
    var tipoMensaje by mutableStateOf(TipoMensaje.INFO); private set
    var jornadaActual by mutableStateOf<Jornada?>(null); private set
    var historial by mutableStateOf<List<Jornada>>(emptyList()); private set

    private var config: ConfigOficina? = null
    private var iniciado = false

    fun iniciar() {
        if (iniciado) return
        iniciado = true
        repositorio.obtenerConfiguracionOficina { r ->
            r.onSuccess { c ->
                config = c
                datosCargados = true
                sincronizarJornadaAbierta()
            }.onFailure {
                avisar(it.message ?: "Error de conexión con el servidor.", TipoMensaje.ERROR)
            }
        }
        cargarHistorial()
    }

    private fun sincronizarJornadaAbierta() {
        repositorio.buscarJornadaAbierta(empleadoId) { r ->
            r.onSuccess { j ->
                jornadaActual = j
                estaTrabajando = j != null
                if (j != null) {
                    avisar("Jornada activa desde ${j.fecha} ${j.horaEntrada} (${j.estatus})", tipoPorEstatus(j.estatus))
                } else {
                    avisar("Listo para iniciar jornada", TipoMensaje.INFO)
                }
            }.onFailure { avisar("No se pudo sincronizar el estado. Revisa tu conexión.", TipoMensaje.ERROR) }
        }
    }

    fun cargarHistorial() {
        repositorio.listarJornadas(empleadoId) { r -> r.onSuccess { historial = it } }
    }

    /** Botón principal: inicia o finaliza la jornada. En ambos casos exige estar dentro de la geocerca. */
    fun alPulsarBotonPrincipal() {
        val c = config ?: return
        if (procesando) return
        if (!ubicacion.tienePermiso()) {
            avisar("Activa el permiso de ubicación para marcar asistencia.", TipoMensaje.ALERTA)
            return
        }
        procesando = true
        ubicacion.obtenerUbicacion { lectura ->
            val error = validarLectura(lectura, c)
            if (error != null) {
                procesando = false
                avisar(error, TipoMensaje.ERROR)
                return@obtenerUbicacion
            }
            if (estaTrabajando) finalizar() else iniciarJornada(c)
        }
    }

    /** Devuelve un mensaje de error o null si la lectura permite marcar. */
    fun validarLectura(lectura: LecturaGps?, c: ConfigOficina): String? {
        if (lectura == null) return "No se obtuvo señal GPS. Reintenta al aire libre."
        if (lectura.esSimulada) return "Se detectó una ubicación simulada. Marcaje rechazado."
        if (lectura.precisionMetros > AsistenciaReglas.PRECISION_MAXIMA_GPS_METROS)
            return "La señal GPS es imprecisa (±${lectura.precisionMetros.toInt()} m). Reintenta."
        val d = ubicacion.distanciaMetros(lectura.latitud, lectura.longitud, c.latitud, c.longitud)
        if (!AsistenciaReglas.estaDentroDelRadio(d, c.radioMetros))
            return "Estás fuera de la sede (${d.toInt()} m; máximo ${c.radioMetros.toInt()} m)."
        return null
    }

    private fun iniciarJornada(c: ConfigOficina) {
        repositorio.registrarEntrada(empleadoId, correo, c.horaEntradaOficial) { r ->
            procesando = false
            r.onSuccess { j ->
                jornadaActual = j
                estaTrabajando = true
                avisar("Jornada iniciada a las ${j.horaEntrada} (${j.estatus})", tipoPorEstatus(j.estatus))
                cargarHistorial()
            }.onFailure { avisar("No se pudo registrar la entrada. Revisa tu conexión.", TipoMensaje.ERROR) }
        }
    }

    private fun finalizar() {
        val id = jornadaActual?.id
        if (id.isNullOrEmpty()) {
            procesando = false
            return
        }
        repositorio.registrarSalida(id) { r ->
            procesando = false
            r.onSuccess { j ->
                jornadaActual = null
                estaTrabajando = false
                avisar("Jornada finalizada a las ${j.horaSalida}", TipoMensaje.EXITO)
                cargarHistorial()
            }.onFailure { avisar("No se pudo registrar la salida. Revisa tu conexión.", TipoMensaje.ERROR) }
        }
    }

    private fun tipoPorEstatus(estatus: String) =
        if (estatus == AsistenciaReglas.ESTATUS_TARDANZA) TipoMensaje.ALERTA else TipoMensaje.EXITO

    private fun avisar(texto: String, tipo: TipoMensaje) {
        mensaje = texto
        tipoMensaje = tipo
    }
}
