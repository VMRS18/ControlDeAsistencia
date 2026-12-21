package com.example.controldeasistencia

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import androidx.core.content.ContextCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

class LocationManager(private val context: Context) : ProveedorUbicacion {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    override fun tienePermiso(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /**
     * Pide una lectura ACTUAL de alta precisión. Ya no se usa lastLocation, que podía devolver
     * una posición antigua tomada dentro de la sede. Sin permiso devuelve null en vez de lanzar
     * SecurityException (antes la app se cerraba).
     */
    override fun obtenerUbicacion(onResult: (LecturaGps?) -> Unit) {
        if (!tienePermiso()) {
            onResult(null)
            return
        }
        try {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { location -> onResult(location?.let { aLectura(it) }) }
                .addOnFailureListener { onResult(null) }
        } catch (e: SecurityException) {
            onResult(null)
        }
    }

    override fun distanciaMetros(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val resultado = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, resultado)
        return resultado[0]
    }

    // Se conserva la función original (usada por PU-01 a PU-03).
    fun estaEnElTrabajo(
        latActual: Double, lonActual: Double,
        latTrabajo: Double, lonTrabajo: Double,
        radioPermitidoMetros: Float
    ): Boolean = AsistenciaReglas.estaDentroDelRadio(
        distanciaMetros(latActual, lonActual, latTrabajo, lonTrabajo), radioPermitidoMetros
    )

    private fun aLectura(location: Location): LecturaGps {
        val simulada = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            location.isMock
        } else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
        return LecturaGps(location.latitude, location.longitude, location.accuracy, simulada)
    }
}
