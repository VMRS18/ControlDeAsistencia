package com.example.controldeasistencia

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de integración ascendentes: ViewModel + AsistenciaReglas + repositorios.
 * Los servicios de Firebase se sustituyen por dobles en memoria (Fakes.kt).
 * Se ejecutan en la JVM pura, sin Robolectric: la lógica ya no depende de Android.
 */
class FlujosIntegracionTest {

    private val uid = "emp-01"
    private fun vmEmpleado(repo: FakeAsistenciaRepository, gps: FakeUbicacion) =
        EmpleadoViewModel(repo, gps, uid, "ana@empresa.pe").also { it.iniciar() }

    // PI-01: al abrir la pantalla se sincroniza la configuración y el estado sin jornada abierta
    @Test
    fun pi01_inicioDePantalla_sinJornadaAbierta() {
        val vm = vmEmpleado(FakeAsistenciaRepository(), FakeUbicacion(FakeUbicacion.enLaSede()))
        assertTrue(vm.datosCargados)
        assertFalse(vm.estaTrabajando)
        assertEquals("Listo para iniciar jornada", vm.mensaje)
    }

    // PI-02: entrada a las 08:12 (hora del servidor) dentro del radio -> Tardanza y jornada abierta
    @Test
    fun pi02_entradaDentroDelRadio_registraTardanza() {
        val repo = FakeAsistenciaRepository(horaServidor = "08:12")
        val vm = vmEmpleado(repo, FakeUbicacion(FakeUbicacion.enLaSede()))
        vm.alPulsarBotonPrincipal()
        assertTrue(vm.estaTrabajando)
        assertEquals(1, repo.jornadas.size)
        assertEquals(AsistenciaReglas.ESTATUS_TARDANZA, repo.jornadas[0].estatus)
        assertEquals("", repo.jornadas[0].horaSalida)
        assertEquals(1, vm.historial.size)
    }

    // PI-03: se recupera una jornada abierta del día anterior (turno que cruza la medianoche)
    @Test
    fun pi03_recuperaJornadaAbiertaDeOtroDia() {
        val repo = FakeAsistenciaRepository(fechaServidor = "2026-12-16", horaServidor = "02:00")
        repo.jornadas += Jornada("j-noche", uid, "ana@empresa.pe", "2026-12-15", "22:00", "", "", AsistenciaReglas.ESTATUS_A_TIEMPO)
        val vm = vmEmpleado(repo, FakeUbicacion(FakeUbicacion.enLaSede()))
        assertTrue(vm.estaTrabajando)
        assertEquals("j-noche", vm.jornadaActual?.id)
        vm.alPulsarBotonPrincipal()
        assertFalse(vm.estaTrabajando)
        assertEquals(4f, repo.jornadas[0].horasTrabajadas(), 0.001f)
    }

    // PI-04: la edición de credenciales usa el flujo de Firebase Auth y no desalinea el perfil
    @Test
    fun pi04_edicionDeCredenciales_enviaRestablecimientoSinCambiarSesion() {
        val repo = FakePersonalRepository().apply { empleados += Empleado("uid-1", "luis@empresa.pe") }
        val vm = AdminViewModel(repo).also { it.cargarEmpleados() }
        vm.editar(vm.empleados[0])
        vm.correo = "otro@empresa.pe" // campo de solo lectura en la interfaz: no debe usarse
        vm.enviarRestablecimiento()
        assertEquals(listOf("luis@empresa.pe"), repo.restablecimientosEnviados)
        assertEquals("luis@empresa.pe", repo.empleados[0].correo)
        assertEquals("admin-uid", repo.sesionActual)
        assertFalse(vm.modoEdicion)
    }

    // PI-05: la salida fuera de la geocerca se bloquea (criterio AC5)
    @Test
    fun pi05_salidaFueraDeLaGeocerca_seBloquea() {
        val repo = FakeAsistenciaRepository()
        val gps = FakeUbicacion(FakeUbicacion.enLaSede())
        val vm = vmEmpleado(repo, gps)
        vm.alPulsarBotonPrincipal()
        gps.lectura = FakeUbicacion.enLaSede(desplazamientoLat = 0.0045) // ~500 m
        vm.alPulsarBotonPrincipal()
        assertTrue(vm.estaTrabajando)
        assertEquals("", repo.jornadas[0].horaSalida)
        assertTrue(vm.mensaje.startsWith("Estás fuera de la sede"))
    }

    // PI-06: una ubicación simulada (mock location) se rechaza aunque caiga dentro del radio
    @Test
    fun pi06_ubicacionSimulada_seRechaza() {
        val repo = FakeAsistenciaRepository()
        val vm = vmEmpleado(repo, FakeUbicacion(FakeUbicacion.enLaSede(simulada = true)))
        vm.alPulsarBotonPrincipal()
        assertFalse(vm.estaTrabajando)
        assertTrue(repo.jornadas.isEmpty())
        assertEquals(TipoMensaje.ERROR, vm.tipoMensaje)
    }

    // PI-07: sin permiso de ubicación no se consulta el GPS ni se cierra la app
    @Test
    fun pi07_sinPermisoDeUbicacion_muestraAviso() {
        val gps = FakeUbicacion(FakeUbicacion.enLaSede(), permiso = false)
        val vm = vmEmpleado(FakeAsistenciaRepository(), gps)
        vm.alPulsarBotonPrincipal()
        assertEquals(0, gps.lecturasSolicitadas)
        assertEquals(TipoMensaje.ALERTA, vm.tipoMensaje)
    }

    // PI-08: el alta valida datos y no reemplaza la sesión del administrador
    @Test
    fun pi08_altaDeEmpleado_validaYConservaSesion() {
        val repo = FakePersonalRepository()
        val vm = AdminViewModel(repo)
        vm.correo = "correo-malo"; vm.contrasena = "123456"
        vm.registrar()
        assertEquals(0, repo.llamadasRegistro)
        vm.correo = "rosa@empresa.pe"; vm.contrasena = "123456"
        vm.registrar()
        assertEquals(1, repo.llamadasRegistro)
        assertEquals(1, vm.empleados.size)
        assertEquals("admin-uid", repo.sesionActual)
    }

    // PI-09: la baja es lógica, conserva el historial y saca al empleado de la nómina
    @Test
    fun pi09_bajaLogica_conservaHistorial() {
        val personal = FakePersonalRepository().apply { empleados += Empleado("emp-01", "ana@empresa.pe") }
        val asistencia = FakeAsistenciaRepository().apply {
            jornadas += Jornada("j1", "emp-01", "ana@empresa.pe", "2026-12-14", "08:00", "16:00", "", AsistenciaReglas.ESTATUS_A_TIEMPO)
        }
        val detalle = DetalleEmpleadoViewModel(asistencia, personal, "emp-01")
        detalle.cargar(AsistenciaReglas.formato("yyyy-MM-dd HH:mm").parse("2026-12-15 09:00")!!)
        assertEquals(8f, detalle.resumen.totalHoras, 0.001f)
        detalle.darDeBaja()
        assertTrue(detalle.dadoDeBaja)
        assertNull(detalle.error)
        val admin = AdminViewModel(personal).also { it.cargarEmpleados() }
        assertTrue(admin.empleados.isEmpty())
        assertEquals(1, asistencia.jornadas.size)
    }
}
