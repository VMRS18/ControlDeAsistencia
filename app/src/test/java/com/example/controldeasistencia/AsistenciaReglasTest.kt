package com.example.controldeasistencia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas unitarias puras (JVM, sin Robolectric) de las reglas de negocio. */
class AsistenciaReglasTest {

    private fun fechaLima(texto: String) = AsistenciaReglas.formato("yyyy-MM-dd HH:mm").parse(texto)!!

    // PU-07: error guessing, formato de hora inválido
    @Test
    fun pu07_formatoDeHoraInvalido_retornaCero() {
        assertEquals(0f, calcularDiferenciaHoras("8:0a", "16:30"), 0.001f)
        assertNull(AsistenciaReglas.minutosDelDia("25:00"))
    }

    // PU-08: valor límite, llegar exactamente a la hora oficial es puntual
    @Test
    fun pu08_entradaALaHoraExacta_esATiempo() {
        assertEquals(AsistenciaReglas.ESTATUS_A_TIEMPO, AsistenciaReglas.clasificarPuntualidad("08:00", "08:00"))
    }

    // PU-09: valor límite, un minuto después es tardanza
    @Test
    fun pu09_entradaUnMinutoTarde_esTardanza() {
        assertEquals(AsistenciaReglas.ESTATUS_TARDANZA, AsistenciaReglas.clasificarPuntualidad("08:01", "08:00"))
    }

    // PU-10: jornada que cruza la medianoche (22:00 -> 06:00 del día siguiente)
    @Test
    fun pu10_jornadaNocturna_calculaOchoHoras() {
        val horas = AsistenciaReglas.calcularHorasJornada("2026-12-14", "22:00", "2026-12-15", "06:00")
        assertEquals(8f, horas, 0.001f)
    }

    // PU-11: el resumen semanal excluye jornadas de semanas anteriores
    @Test
    fun pu11_resumenSemanal_soloSumaLaSemanaActual() {
        val jornadas = listOf(
            Jornada(id = "1", fecha = "2026-12-14", horaEntrada = "08:00", horaSalida = "16:00"),           // lunes, semana actual
            Jornada(id = "2", fecha = "2026-12-16", horaEntrada = "08:00", horaSalida = "12:30"),           // miércoles, semana actual
            Jornada(id = "3", fecha = "2026-12-07", horaEntrada = "08:00", horaSalida = "17:00"),           // semana anterior
            Jornada(id = "4", fecha = "2026-12-17", horaEntrada = "08:05", horaSalida = "", estatus = AsistenciaReglas.ESTATUS_TARDANZA) // abierta
        )
        val r = AsistenciaReglas.resumenSemanal(jornadas, fechaLima("2026-12-17 10:00"))
        assertEquals(12.5f, r.totalHoras, 0.001f)
        assertEquals(8f, r.horasPorDia[0], 0.001f)
        assertEquals(4.5f, r.horasPorDia[2], 0.001f)
        assertEquals(3, r.aTiempo)
        assertEquals(1, r.tardanzas)
    }

    // PU-12: valor límite de la escala del gráfico (más de 12 h no desborda)
    @Test
    fun pu12_proporcionBarra_seLimitaAUno() {
        assertEquals(1f, AsistenciaReglas.proporcionBarra(15f), 0.001f)
        assertEquals(0.5f, AsistenciaReglas.proporcionBarra(6f), 0.001f)
        assertEquals(0f, AsistenciaReglas.proporcionBarra(-2f), 0.001f)
    }

    // PU-13: partición de equivalencia de correos
    @Test
    fun pu13_validacionDeCorreo() {
        assertTrue(AsistenciaReglas.esCorreoValido("empleado@empresa.pe"))
        assertFalse(AsistenciaReglas.esCorreoValido("empleado@"))
        assertFalse(AsistenciaReglas.esCorreoValido(""))
    }

    // PU-14: valor límite de la contraseña (mínimo 6 caracteres de Firebase)
    @Test
    fun pu14_validacionDeContrasena() {
        assertFalse(AsistenciaReglas.esContrasenaValida("12345"))
        assertTrue(AsistenciaReglas.esContrasenaValida("123456"))
    }

    // PU-15: enrutamiento por rol y bloqueo de cuentas dadas de baja
    @Test
    fun pu15_destinoPorRol() {
        assertEquals("admin", AsistenciaReglas.destinoPorRol("admin", activo = true))
        assertEquals("empleado", AsistenciaReglas.destinoPorRol("empleado", activo = true))
        assertNull(AsistenciaReglas.destinoPorRol("empleado", activo = false))
        assertNull(AsistenciaReglas.destinoPorRol(null, activo = true))
    }

    // PU-16: conversión del documento de Firestore a modelo y jornada abierta sin horas
    @Test
    fun pu16_jornadaDesdeMapa_abiertaNoSumaHoras() {
        val j = Jornada.desdeMapa("x1", mapOf(
            "empleado_id" to "emp-01", "fecha" to "2026-12-15", "hora_entrada" to "08:10",
            "hora_salida" to "", "estatus" to "Tardanza"
        ))
        assertTrue(j.estaAbierta)
        assertEquals(0f, j.horasTrabajadas(), 0.001f)
        assertEquals("Tardanza", j.estatus)
        assertEquals(AsistenciaReglas.ESTATUS_A_TIEMPO, Jornada.desdeMapa("x2", emptyMap()).estatus)
    }
}
