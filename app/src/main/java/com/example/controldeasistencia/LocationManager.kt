package com.example.controldeasistencia

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.tasks.Task

class LocationManager(private val context: Context) {

    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)

    // Función para obtener la ubicación actual del GPS del móvil
    @SuppressLint("MissingPermission")
    fun obtenerUbicacionActual(onResult: (Location?) -> Unit) {
        fusedLocationClient.lastLocation.addOnCompleteListener { task ->
            if (task.isSuccessful && task.result != null) {
                onResult(task.result)
            } else {
                // Si la última ubicación conocida es nula, intentamos pedirla en tiempo real
                fusedLocationClient.getCurrentLocation(
                    com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY,
                    null
                ).addOnSuccessListener { location ->
                    onResult(location)
                }.addOnFailureListener {
                    onResult(null)
                }
            }
        }
    }

    // El núcleo matemático: Compara el GPS del móvil con las coordenadas del trabajo
    fun estaEnElTrabajo(
        latActual: Double, lonActual: Double,
        latTrabajo: Double, lonTrabajo: Double,
        radioPermitidoMetros: Float
    ): Boolean {
        val resultadoDistancia = FloatArray(1)

        // Función nativa de Android para calcular la distancia exacta en metros en línea recta
        Location.distanceBetween(
            latActual, lonActual,
            latTrabajo, lonTrabajo,
            resultadoDistancia
        )

        val metrosDeDistancia = resultadoDistancia[0]

        // Si la distancia es menor o igual al radio permitido, significa que ya está en la oficina
        return metrosDeDistancia <= radioPermitidoMetros
    }
}
