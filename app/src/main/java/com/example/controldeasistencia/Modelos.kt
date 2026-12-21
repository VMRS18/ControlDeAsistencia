package com.example.controldeasistencia

data class Jornada(
    val id: String = "",
    val empleadoId: String = "",
    val correo: String = "",
    val fecha: String = "",
    val horaEntrada: String = "",
    val horaSalida: String = "",
    val fechaSalida: String = "",
    val estatus: String = AsistenciaReglas.ESTATUS_A_TIEMPO
) {
    val estaAbierta: Boolean get() = horaSalida.isBlank()

    fun horasTrabajadas(): Float =
        if (estaAbierta) 0f
        else AsistenciaReglas.calcularHorasJornada(fecha, horaEntrada, fechaSalida, horaSalida)

    companion object {
        fun desdeMapa(id: String, datos: Map<String, Any?>): Jornada = Jornada(
            id = id,
            empleadoId = datos["empleado_id"]?.toString() ?: "",
            correo = datos["correo"]?.toString() ?: "",
            fecha = datos["fecha"]?.toString() ?: "",
            horaEntrada = datos["hora_entrada"]?.toString() ?: "",
            horaSalida = datos["hora_salida"]?.toString() ?: "",
            fechaSalida = datos["fecha_salida"]?.toString() ?: "",
            estatus = datos["estatus"]?.toString() ?: AsistenciaReglas.ESTATUS_A_TIEMPO
        )
    }
}

data class ConfigOficina(
    val latitud: Double,
    val longitud: Double,
    val radioMetros: Float,
    val horaEntradaOficial: String
)

data class Empleado(val id: String, val correo: String, val activo: Boolean = true)

data class LecturaGps(
    val latitud: Double,
    val longitud: Double,
    val precisionMetros: Float,
    val esSimulada: Boolean
)
