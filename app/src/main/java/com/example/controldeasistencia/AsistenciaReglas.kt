package com.example.controldeasistencia

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Reglas de negocio puras (sin Android ni Firebase) para poder probarlas en la JVM.
 * Todas las horas se interpretan en la zona horaria de la sede (America/Lima).
 */
object AsistenciaReglas {

    val ZONA_SEDE: TimeZone = TimeZone.getTimeZone("America/Lima")
    const val ESTATUS_A_TIEMPO = "A tiempo"
    const val ESTATUS_TARDANZA = "Tardanza"
    const val ESCALA_MAX_HORAS = 12f
    const val PRECISION_MAXIMA_GPS_METROS = 100f

    private val PATRON_HORA = Regex("^([01]\\d|2[0-3]):([0-5]\\d)$")
    private val PATRON_FECHA = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val PATRON_CORREO = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

    /** "HH:mm" -> minutos desde medianoche, o null si el formato no es válido. */
    fun minutosDelDia(hora: String): Int? {
        val m = PATRON_HORA.matchEntire(hora.trim()) ?: return null
        return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
    }

    /**
     * Horas entre dos marcas del mismo día. Devuelve 0 si falta un dato, si el formato
     * es inválido o si la salida es anterior a la entrada (corrige DEF-01).
     */
    fun calcularDiferenciaHoras(entrada: String, salida: String): Float {
        val e = minutosDelDia(entrada) ?: return 0f
        val s = minutosDelDia(salida) ?: return 0f
        if (s < e) return 0f
        return (s - e) / 60f
    }

    /**
     * Horas de una jornada que puede cruzar la medianoche (fecha de salida distinta).
     * Si no se registró fecha de salida se asume el mismo día.
     */
    fun calcularHorasJornada(
        fechaEntrada: String, horaEntrada: String,
        fechaSalida: String, horaSalida: String
    ): Float {
        val fSalida = fechaSalida.ifBlank { fechaEntrada }
        if (fSalida == fechaEntrada) return calcularDiferenciaHoras(horaEntrada, horaSalida)
        val inicio = aMilisegundos(fechaEntrada, horaEntrada) ?: return 0f
        val fin = aMilisegundos(fSalida, horaSalida) ?: return 0f
        if (fin <= inicio) return 0f
        return (fin - inicio) / 3_600_000f
    }

    private fun aMilisegundos(fecha: String, hora: String): Long? {
        if (!PATRON_FECHA.matches(fecha) || minutosDelDia(hora) == null) return null
        return try {
            formato("yyyy-MM-dd HH:mm").parse("$fecha $hora")?.time
        } catch (e: Exception) {
            null
        }
    }

    /** Clasifica la entrada frente a la hora oficial ("HH:mm"). Llegar a la hora exacta es puntual. */
    fun clasificarPuntualidad(horaEntrada: String, horaOficial: String, toleranciaMinutos: Int = 0): String {
        val e = minutosDelDia(horaEntrada) ?: return ESTATUS_TARDANZA
        val o = minutosDelDia(horaOficial) ?: return ESTATUS_A_TIEMPO
        return if (e > o + toleranciaMinutos) ESTATUS_TARDANZA else ESTATUS_A_TIEMPO
    }

    fun estaDentroDelRadio(distanciaMetros: Float, radioMetros: Float): Boolean =
        distanciaMetros >= 0f && radioMetros > 0f && distanciaMetros <= radioMetros

    fun esCorreoValido(correo: String): Boolean = PATRON_CORREO.matches(correo.trim())

    /** Firebase Authentication exige al menos 6 caracteres. */
    fun esContrasenaValida(contrasena: String): Boolean = contrasena.length >= 6

    /** Altura relativa de una barra (0..1). Evita que la barra se salga del lienzo. */
    fun proporcionBarra(horas: Float, escalaMax: Float = ESCALA_MAX_HORAS): Float {
        if (escalaMax <= 0f || horas <= 0f) return 0f
        return (horas / escalaMax).coerceIn(0f, 1f)
    }

    /** Destino de navegación según el rol leído de Firestore. */
    fun destinoPorRol(rol: String?, activo: Boolean): String? = when {
        !activo -> null
        rol == "admin" -> "admin"
        rol == "empleado" -> "empleado"
        else -> null
    }

    /**
     * Resumen de la semana en curso (lunes a domingo). Solo suma jornadas de esa semana;
     * las barras muestran de lunes a viernes. Corrige el total "semanal" que sumaba todo el historial.
     */
    fun resumenSemanal(jornadas: List<Jornada>, hoy: Date = Date()): ResumenSemanal {
        val cal = Calendar.getInstance(ZONA_SEDE).apply {
            time = hoy
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val lunes = cal.timeInMillis
        val siguienteLunes = lunes + 7L * 24 * 3_600_000
        val porDia = FloatArray(5)
        var total = 0f
        var aTiempo = 0
        var tardanzas = 0
        val fmt = formato("yyyy-MM-dd")
        for (j in jornadas) {
            if (j.estatus == ESTATUS_TARDANZA) tardanzas++ else aTiempo++
            val fecha = try { fmt.parse(j.fecha) } catch (e: Exception) { null } ?: continue
            if (fecha.time < lunes || fecha.time >= siguienteLunes) continue
            val horas = j.horasTrabajadas()
            total += horas
            val c = Calendar.getInstance(ZONA_SEDE).apply { time = fecha }
            val indice = c.get(Calendar.DAY_OF_WEEK) - Calendar.MONDAY
            if (indice in 0..4) porDia[indice] += horas
        }
        return ResumenSemanal(total, porDia.toList(), aTiempo, tardanzas)
    }

    fun formato(patron: String): SimpleDateFormat =
        SimpleDateFormat(patron, Locale.US).apply { timeZone = ZONA_SEDE }
}

/** Se mantiene la firma original para no romper llamadas ni pruebas existentes. */
fun calcularDiferenciaHoras(entrada: String, salida: String): Float =
    AsistenciaReglas.calcularDiferenciaHoras(entrada, salida)

data class ResumenSemanal(
    val totalHoras: Float,
    val horasPorDia: List<Float>,
    val aTiempo: Int,
    val tardanzas: Int
)
