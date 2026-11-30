package com.itz.compartido.model

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

// ---------------- Enumeraciones ----------------
enum class Rol { PASAJERO, CONDUCTOR, ADMIN }
enum class EstadoVerificacion { PENDIENTE, APROBADA, RECHAZADA }
enum class EstadoViaje { PROGRAMADO, EN_CURSO, FINALIZADO, CANCELADO }
/** Fases del recorrido (2.1): abordaje -> desplazamiento (en ruta) -> descenso (finalizar). */
enum class FaseViaje { ABORDAJE, EN_RUTA }
enum class EstadoSolicitud { PENDIENTE, ACEPTADA, RECHAZADA, CANCELADA }
enum class NivelRiesgo { BAJO, MEDIO, ALTO }
enum class EstadoPago { PENDIENTE, CONFIRMADO }
enum class TipoIncidencia(val etiqueta: String) {
    SOS("Emergencia SOS"), SEGURIDAD("Seguridad"), FUNCIONAMIENTO("Funcionamiento de la app")
}
enum class EstadoIncidencia { PENDIENTE, ATENDIDA }

// ---------------- Dominio ----------------
data class GeoPunto(val lat: Double, val lon: Double, val nombre: String = "") {
    /** Distancia aproximada por carretera: haversine x 1.3 (factor de sinuosidad). */
    fun distanciaKm(o: GeoPunto): Double {
        val r = 6371.0
        val dLat = Math.toRadians(o.lat - lat)
        val dLon = Math.toRadians(o.lon - lon)
        val a = sin(dLat / 2).pow(2) + cos(Math.toRadians(lat)) * cos(Math.toRadians(o.lat)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a)) * 1.3
    }
}

data class Vehiculo(
    val idVehiculo: Int,
    val conductorId: Int,
    val placas: String,
    val modelo: String,
    val color: String,
    val capacidadAsientos: Int
) {
    val descripcion get() = "$modelo $color"
}

data class Usuario(
    val idUsuario: Int,
    val nombre: String,
    val matricula: String,
    val correoInstitucional: String,
    val passwordHash: String,
    val rol: Rol = Rol.PASAJERO,
    val verificacion: EstadoVerificacion = EstadoVerificacion.PENDIENTE,
    val motivoRechazo: String = "",
    val telefono: String = "",
    val carrera: String = "",
    val semestre: Int = 0,
    val contactoEmergenciaNombre: String = "",
    val contactoEmergenciaTel: String = "",
    val licencia: String = "",
    val documentosVerificados: Boolean = false,
    val suspendido: Boolean = false,
    val calificacionProm: Double = 0.0,
    val numCalificaciones: Int = 0,
    val viajesRealizados: Int = 0,
    val fotoUri: String? = null
) {
    val verificado get() = verificacion == EstadoVerificacion.APROBADA
}

data class RutaSegura(
    val puntosGPS: List<Pair<Float, Float>>,
    val nivelRiesgo: NivelRiesgo,
    val zonasSeguras: List<String>
) {
    companion object {
        /** calcularRutaOptima(): versión MVP simulada. Sustituir por una API de rutas real. */
        fun calcular(origen: GeoPunto, destino: GeoPunto, hora: LocalTime): RutaSegura {
            val n = 14
            val fase = (abs(origen.nombre.hashCode()) % 100) / 100f * 3f
            val pts = (0..n).map { i ->
                val t = i / n.toFloat()
                val x = 0.08f + 0.84f * t
                val y = 0.80f - 0.60f * t + 0.07f * sin(t * 2f * PI.toFloat() + fase)
                x to y
            }
            val riesgo = when {
                hora.hour >= 22 || hora.hour < 5 -> NivelRiesgo.ALTO
                hora.hour >= 20 || hora.hour < 6 -> NivelRiesgo.MEDIO
                else -> NivelRiesgo.BAJO
            }
            return RutaSegura(pts, riesgo, listOf("Gasolinera con vigilancia", "Plaza principal", "Módulo de seguridad", "Acceso al ITZ"))
        }
    }
}

data class Viaje(
    val idViaje: Int,
    val conductorId: Int,
    val vehiculoId: Int,
    val origen: GeoPunto,
    val destino: GeoPunto,
    val zona: String,
    val fecha: LocalDate,
    val horaSalida: LocalTime,
    val plazasOfrecidas: Int,
    val plazasDisponibles: Int,
    val aportePorPlaza: Double,
    val accesible: Boolean,
    val equipaje: Boolean,
    val estado: EstadoViaje,
    val fase: FaseViaje?,
    val distanciaKm: Double,
    val duracionMin: Int,
    val ruta: RutaSegura
) {
    val salida: LocalDateTime get() = LocalDateTime.of(fecha, horaSalida)
    val llegadaEstimada: LocalTime get() = horaSalida.plusMinutes(duracionMin.toLong())
}

data class Solicitud(
    val idSolicitud: Int,
    val viajeId: Int,
    val pasajeroId: Int,
    val plazas: Int,
    val fecha: LocalDateTime,
    val estado: EstadoSolicitud,
    val abordo: Boolean = false
)

data class Calificacion(
    val viajeId: Int,
    val deUsuarioId: Int,
    val aUsuarioId: Int,
    val puntuacion: Int,
    val comentario: String
)

data class Pago(
    val idPago: Int,
    val viajeId: Int,
    val solicitudId: Int,
    val pasajeroId: Int,
    val monto: Double,
    val estado: EstadoPago,
    val fecha: LocalDateTime
)

data class Mensaje(
    val idMensaje: Int,
    val viajeId: Int,
    val deId: Int,
    val aId: Int,
    val contenido: String,
    val hora: LocalDateTime,
    val leido: Boolean = false,
    val sistema: Boolean = false
)

data class Conversacion(val viajeId: Int, val otroId: Int, val ultimo: Mensaje?, val sinLeer: Int)

data class Notificacion(
    val id: Int,
    val usuarioId: Int,
    val titulo: String,
    val mensaje: String,
    val hora: LocalDateTime,
    val leida: Boolean = false
)

data class Incidencia(
    val idIncidencia: Int,
    val viajeId: Int,
    val reportaId: Int,
    val relacionadoId: Int?,
    val tipo: TipoIncidencia,
    val descripcion: String,
    val lat: Double?,
    val lon: Double?,
    val fecha: LocalDateTime,
    val estado: EstadoIncidencia = EstadoIncidencia.PENDIENTE
)

data class ReporteUso(
    val usuarios: Int,
    val conductores: Int,
    val cuentasPendientes: Int,
    val viajesPublicados: Int,
    val viajesFinalizados: Int,
    val solicitudes: Int,
    val calificacionGlobal: Double,
    val incidenciasPendientes: Int
)
