package com.itz.compartido.data

import android.content.Context
import com.itz.compartido.model.*
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.text.Normalizer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.atomic.AtomicInteger

/**
 * Repositorio en memoria que simula el servidor y la base de datos del MVP (capa de lógica + datos de 2.2).
 * Las operaciones que modifican cupos son atómicas (synchronized) para evitar reservas simultáneas
 * que excedan la capacidad. Para producción se reemplaza por una API REST sobre PostgreSQL (ver /database).
 */
object ItzRepository {

    const val DOMINIO_ITZ = "@zacatepec.tecnm.mx"

    /** Permite que el usuario se verifique solo (solo para demostración). En producción debe ser false. */
    const val MODO_DEMO = true

    // Parámetros del aporte sugerido (supuestos editables)
    const val PRECIO_GASOLINA = 24.0
    const val RENDIMIENTO_KM_L = 12.0
    const val VELOCIDAD_PROMEDIO_KMH = 45.0

    val ITZ = GeoPunto(18.6544, -99.1853, "ITZ (Zacatepec)")

    val ZONAS: Map<String, GeoPunto> = linkedMapOf(
        "Zacatepec" to GeoPunto(18.6537, -99.1840, "Zacatepec centro"),
        "Jojutla" to GeoPunto(18.6150, -99.1830, "Jojutla centro"),
        "Tlaquiltenango" to GeoPunto(18.6330, -99.1670, "Tlaquiltenango"),
        "Cuautla" to GeoPunto(18.8120, -98.9540, "Cuautla centro"),
        "Jiutepec" to GeoPunto(18.8820, -99.1740, "Jiutepec"),
        "Cuernavaca" to GeoPunto(18.9186, -99.2342, "Cuernavaca centro")
    )

    private val lock = Any()
    private val idUsuario = AtomicInteger(100)
    private val idVehiculo = AtomicInteger(100)
    private val idViaje = AtomicInteger(0)
    private val idSolicitud = AtomicInteger(0)
    private val idPago = AtomicInteger(0)
    private val idMensaje = AtomicInteger(0)
    private val idAviso = AtomicInteger(0)
    private val idIncidencia = AtomicInteger(0)

    private fun hash(correo: String, pass: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(("itz:" + correo.trim().lowercase() + ":" + pass).toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun nuevoViaje(
        conductorId: Int, vehiculoId: Int, zona: String, origen: GeoPunto, destino: GeoPunto,
        fecha: LocalDate, hora: LocalTime, plazas: Int, aporte: Double, accesible: Boolean, equipaje: Boolean
    ): Viaje {
        val km = origen.distanciaKm(destino)
        return Viaje(
            idViaje = idViaje.incrementAndGet(), conductorId = conductorId, vehiculoId = vehiculoId,
            origen = origen, destino = destino, zona = zona, fecha = fecha, horaSalida = hora,
            plazasOfrecidas = plazas, plazasDisponibles = plazas, aportePorPlaza = aporte,
            accesible = accesible, equipaje = equipaje, estado = EstadoViaje.PROGRAMADO, fase = null,
            distanciaKm = km, duracionMin = maxOf(5, (km / VELOCIDAD_PROMEDIO_KMH * 60).toInt()),
            ruta = RutaSegura.calcular(origen, destino, hora)
        )
    }

    private fun semilla(
        id: Int, nombre: String, matricula: String, correo: String, pass: String, rol: Rol = Rol.PASAJERO,
        verif: EstadoVerificacion = EstadoVerificacion.APROBADA, carrera: String = "Ing. en Sistemas Computacionales",
        semestre: Int = 5, licencia: String = "", docs: Boolean = false, cal: Double = 0.0, nCal: Int = 0, viajes: Int = 0,
        contacto: String = ""
    ) = Usuario(
        idUsuario = id, nombre = nombre, matricula = matricula, correoInstitucional = correo,
        passwordHash = hash(correo, pass), rol = rol, verificacion = verif, telefono = "7341000000",
        carrera = carrera, semestre = semestre, contactoEmergenciaNombre = if (contacto.isEmpty()) "" else "Familiar",
        contactoEmergenciaTel = contacto, licencia = licencia, documentosVerificados = docs,
        calificacionProm = cal, numCalificaciones = nCal, viajesRealizados = viajes
    )

    // ---------------- Estado ----------------
    private val _usuarios = MutableStateFlow(
        listOf(
            semilla(1, "Administración ITZ", "10000001", "admin$DOMINIO_ITZ", "admin123", Rol.ADMIN, carrera = "", semestre = 0, docs = true),
            semilla(2, "Carlos Ramírez", "21090101", "l21090101$DOMINIO_ITZ", "123456", Rol.CONDUCTOR, semestre = 7,
                licencia = "MOR123456", docs = true, cal = 4.7, nCal = 12, viajes = 38, contacto = "7341112200"),
            semilla(3, "Luis Herrera", "21090102", "l21090102$DOMINIO_ITZ", "123456", Rol.CONDUCTOR, carrera = "Ing. Industrial",
                semestre = 9, licencia = "MOR654321", docs = true, cal = 4.3, nCal = 8, viajes = 21, contacto = "7341223300"),
            semilla(4, "Sofía Vargas", "21090145", "l21090145$DOMINIO_ITZ", "123456", cal = 4.9, nCal = 5, viajes = 5, contacto = "7341334400"),
            semilla(5, "Mariana Torres", "21090160", "l21090160$DOMINIO_ITZ", "123456", Rol.CONDUCTOR, carrera = "Ing. Civil",
                semestre = 3, licencia = "MOR987654", docs = false),
            semilla(6, "Pedro Solís", "21090170", "l21090170$DOMINIO_ITZ", "123456", verif = EstadoVerificacion.PENDIENTE, semestre = 1)
        )
    )
    private val _vehiculos = MutableStateFlow(
        listOf(
            Vehiculo(1, 2, "XYZ-123-A", "Nissan Versa", "Gris", 4),
            Vehiculo(2, 2, "LKM-4821", "Toyota Yaris", "Blanco", 3),
            Vehiculo(3, 3, "ABC-456-B", "Chevrolet Aveo", "Rojo", 3),
            Vehiculo(4, 5, "DEF-789-C", "Kia Rio", "Azul", 4)
        )
    )
    private val _viajes = MutableStateFlow(
        run {
            val d1 = LocalDate.now().plusDays(1)
            val d2 = LocalDate.now().plusDays(2)
            listOf(
                nuevoViaje(2, 1, "Jojutla", ZONAS.getValue("Jojutla"), ITZ, d1, LocalTime.of(7, 0), 3, 25.0, accesible = false, equipaje = false),
                nuevoViaje(2, 2, "Jojutla", ITZ, ZONAS.getValue("Jojutla"), d1, LocalTime.of(15, 30), 3, 25.0, accesible = false, equipaje = true),
                nuevoViaje(3, 3, "Cuautla", ZONAS.getValue("Cuautla"), ITZ, d1, LocalTime.of(6, 30), 2, 55.0, accesible = false, equipaje = true),
                nuevoViaje(3, 3, "Cuernavaca", ZONAS.getValue("Cuernavaca"), ITZ, d2, LocalTime.of(6, 0), 2, 60.0, accesible = true, equipaje = false)
            )
        }
    )
    private val _solicitudes = MutableStateFlow<List<Solicitud>>(emptyList())
    private val _calificaciones = MutableStateFlow<List<Calificacion>>(emptyList())
    private val _pagos = MutableStateFlow<List<Pago>>(emptyList())
    private val _mensajes = MutableStateFlow<List<Mensaje>>(emptyList())
    private val _avisos = MutableStateFlow<List<Notificacion>>(emptyList())
    private val _incidencias = MutableStateFlow<List<Incidencia>>(emptyList())
    private val _sesionId = MutableStateFlow<Int?>(null)
    private val codigosRecuperacion = HashMap<String, String>()
    private val _eventos = MutableSharedFlow<Notificacion>(extraBufferCapacity = 32)

    val usuarios: StateFlow<List<Usuario>> = _usuarios
    val vehiculos: StateFlow<List<Vehiculo>> = _vehiculos
    val viajes: StateFlow<List<Viaje>> = _viajes
    val solicitudes: StateFlow<List<Solicitud>> = _solicitudes
    val calificaciones: StateFlow<List<Calificacion>> = _calificaciones
    val pagos: StateFlow<List<Pago>> = _pagos
    val mensajes: StateFlow<List<Mensaje>> = _mensajes
    val avisos: StateFlow<List<Notificacion>> = _avisos
    val incidencias: StateFlow<List<Incidencia>> = _incidencias
    val sesionId: StateFlow<Int?> = _sesionId
    /** Eventos para mostrar notificaciones del sistema (RF-12). */
    val eventos: SharedFlow<Notificacion> = _eventos

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        cargarDatos()
    }

    private fun guardarDatos() {
        val ctx = appContext ?: return
        try {
            val root = JSONObject()

            val arrUsers = JSONArray()
            _usuarios.value.forEach { u ->
                val o = JSONObject()
                o.put("idUsuario", u.idUsuario)
                o.put("nombre", u.nombre)
                o.put("matricula", u.matricula)
                o.put("correoInstitucional", u.correoInstitucional)
                o.put("passwordHash", u.passwordHash)
                o.put("rol", u.rol.name)
                o.put("verificacion", u.verificacion.name)
                o.put("motivoRechazo", u.motivoRechazo)
                o.put("telefono", u.telefono)
                o.put("carrera", u.carrera)
                o.put("semestre", u.semestre)
                o.put("contactoEmergenciaNombre", u.contactoEmergenciaNombre)
                o.put("contactoEmergenciaTel", u.contactoEmergenciaTel)
                o.put("licencia", u.licencia)
                o.put("documentosVerificados", u.documentosVerificados)
                o.put("suspendido", u.suspendido)
                o.put("calificacionProm", u.calificacionProm)
                o.put("numCalificaciones", u.numCalificaciones)
                o.put("viajesRealizados", u.viajesRealizados)
                o.put("fotoUri", u.fotoUri ?: "")
                arrUsers.put(o)
            }
            root.put("usuarios", arrUsers)

            val arrVeh = JSONArray()
            _vehiculos.value.forEach { v ->
                val o = JSONObject()
                o.put("idVehiculo", v.idVehiculo)
                o.put("conductorId", v.conductorId)
                o.put("placas", v.placas)
                o.put("modelo", v.modelo)
                o.put("color", v.color)
                o.put("capacidadAsientos", v.capacidadAsientos)
                arrVeh.put(o)
            }
            root.put("vehiculos", arrVeh)

            val arrViajes = JSONArray()
            _viajes.value.forEach { v ->
                val o = JSONObject()
                o.put("idViaje", v.idViaje)
                o.put("conductorId", v.conductorId)
                o.put("vehiculoId", v.vehiculoId)
                val orig = JSONObject()
                orig.put("lat", v.origen.lat)
                orig.put("lon", v.origen.lon)
                orig.put("nombre", v.origen.nombre)
                o.put("origen", orig)
                val dest = JSONObject()
                dest.put("lat", v.destino.lat)
                dest.put("lon", v.destino.lon)
                dest.put("nombre", v.destino.nombre)
                o.put("destino", dest)
                o.put("zona", v.zona)
                o.put("fecha", v.fecha.toString())
                o.put("horaSalida", v.horaSalida.toString())
                o.put("plazasOfrecidas", v.plazasOfrecidas)
                o.put("plazasDisponibles", v.plazasDisponibles)
                o.put("aportePorPlaza", v.aportePorPlaza)
                o.put("accesible", v.accesible)
                o.put("equipaje", v.equipaje)
                o.put("estado", v.estado.name)
                o.put("fase", v.fase?.name ?: "")
                o.put("distanciaKm", v.distanciaKm)
                o.put("duracionMin", v.duracionMin)
                arrViajes.put(o)
            }
            root.put("viajes", arrViajes)

            val arrSol = JSONArray()
            _solicitudes.value.forEach { s ->
                val o = JSONObject()
                o.put("idSolicitud", s.idSolicitud)
                o.put("viajeId", s.viajeId)
                o.put("pasajeroId", s.pasajeroId)
                o.put("plazas", s.plazas)
                o.put("estado", s.estado.name)
                o.put("fecha", s.fecha.toString())
                o.put("abordo", s.abordo)
                arrSol.put(o)
            }
            root.put("solicitudes", arrSol)

            val arrPagos = JSONArray()
            _pagos.value.forEach { p ->
                val o = JSONObject()
                o.put("idPago", p.idPago)
                o.put("viajeId", p.viajeId)
                o.put("solicitudId", p.solicitudId)
                o.put("pasajeroId", p.pasajeroId)
                o.put("monto", p.monto)
                o.put("estado", p.estado.name)
                o.put("fecha", p.fecha.toString())
                arrPagos.put(o)
            }
            root.put("pagos", arrPagos)

            val arrMsg = JSONArray()
            _mensajes.value.forEach { m ->
                val o = JSONObject()
                o.put("idMensaje", m.idMensaje)
                o.put("viajeId", m.viajeId)
                o.put("deId", m.deId)
                o.put("aId", m.aId)
                o.put("contenido", m.contenido)
                o.put("hora", m.hora.toString())
                o.put("leido", m.leido)
                o.put("sistema", m.sistema)
                arrMsg.put(o)
            }
            root.put("mensajes", arrMsg)

            val arrInc = JSONArray()
            _incidencias.value.forEach { i ->
                val o = JSONObject()
                o.put("idIncidencia", i.idIncidencia)
                o.put("viajeId", i.viajeId)
                o.put("reportaId", i.reportaId)
                o.put("relacionadoId", i.relacionadoId ?: -1)
                o.put("tipo", i.tipo.name)
                o.put("descripcion", i.descripcion)
                o.put("lat", i.lat ?: 0.0)
                o.put("lon", i.lon ?: 0.0)
                o.put("fecha", i.fecha.toString())
                o.put("estado", i.estado.name)
                arrInc.put(o)
            }
            root.put("incidencias", arrInc)

            root.put("sesionId", _sesionId.value ?: -1)

            ctx.getSharedPreferences("itz_repo_db", Context.MODE_PRIVATE)
                .edit()
                .putString("data_v1", root.toString())
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun cargarDatos() {
        val ctx = appContext ?: return
        val jsonStr = ctx.getSharedPreferences("itz_repo_db", Context.MODE_PRIVATE).getString("data_v1", null) ?: return
        try {
            val root = JSONObject(jsonStr)

            if (root.has("usuarios")) {
                val arr = root.getJSONArray("usuarios")
                val list = mutableListOf<Usuario>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Usuario(
                        idUsuario = o.getInt("idUsuario"),
                        nombre = o.getString("nombre"),
                        matricula = o.getString("matricula"),
                        correoInstitucional = o.getString("correoInstitucional"),
                        passwordHash = o.getString("passwordHash"),
                        rol = Rol.valueOf(o.getString("rol")),
                        verificacion = EstadoVerificacion.valueOf(o.getString("verificacion")),
                        motivoRechazo = o.optString("motivoRechazo", ""),
                        telefono = o.optString("telefono", ""),
                        carrera = o.optString("carrera", ""),
                        semestre = o.optInt("semestre", 0),
                        contactoEmergenciaNombre = o.optString("contactoEmergenciaNombre", ""),
                        contactoEmergenciaTel = o.optString("contactoEmergenciaTel", ""),
                        licencia = o.optString("licencia", ""),
                        documentosVerificados = o.optBoolean("documentosVerificados", false),
                        suspendido = o.optBoolean("suspendido", false),
                        calificacionProm = o.optDouble("calificacionProm", 0.0),
                        numCalificaciones = o.optInt("numCalificaciones", 0),
                        viajesRealizados = o.optInt("viajesRealizados", 0),
                        fotoUri = o.optString("fotoUri", "").ifBlank { null }
                    ))
                }
                _usuarios.value = list
                val maxId = list.maxOfOrNull { it.idUsuario } ?: 100
                if (maxId >= idUsuario.get()) idUsuario.set(maxId)
            }

            if (root.has("vehiculos")) {
                val arr = root.getJSONArray("vehiculos")
                val list = mutableListOf<Vehiculo>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Vehiculo(
                        idVehiculo = o.getInt("idVehiculo"),
                        conductorId = o.getInt("conductorId"),
                        placas = o.getString("placas"),
                        modelo = o.getString("modelo"),
                        color = o.getString("color"),
                        capacidadAsientos = o.getInt("capacidadAsientos")
                    ))
                }
                _vehiculos.value = list
                val maxId = list.maxOfOrNull { it.idVehiculo } ?: 100
                if (maxId >= idVehiculo.get()) idVehiculo.set(maxId)
            }

            if (root.has("viajes")) {
                val arr = root.getJSONArray("viajes")
                val list = mutableListOf<Viaje>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val origObj = o.getJSONObject("origen")
                    val origen = GeoPunto(origObj.getDouble("lat"), origObj.getDouble("lon"), origObj.getString("nombre"))
                    val destObj = o.getJSONObject("destino")
                    val destino = GeoPunto(destObj.getDouble("lat"), destObj.getDouble("lon"), destObj.getString("nombre"))
                    val fecha = LocalDate.parse(o.getString("fecha"))
                    val hora = LocalTime.parse(o.getString("horaSalida"))
                    val faseStr = o.optString("fase", "")
                    val fase = if (faseStr.isNotBlank()) FaseViaje.valueOf(faseStr) else null

                    list.add(Viaje(
                        idViaje = o.getInt("idViaje"),
                        conductorId = o.getInt("conductorId"),
                        vehiculoId = o.getInt("vehiculoId"),
                        origen = origen,
                        destino = destino,
                        zona = o.getString("zona"),
                        fecha = fecha,
                        horaSalida = hora,
                        plazasOfrecidas = o.getInt("plazasOfrecidas"),
                        plazasDisponibles = o.getInt("plazasDisponibles"),
                        aportePorPlaza = o.getDouble("aportePorPlaza"),
                        accesible = o.getBoolean("accesible"),
                        equipaje = o.getBoolean("equipaje"),
                        estado = EstadoViaje.valueOf(o.getString("estado")),
                        fase = fase,
                        distanciaKm = o.getDouble("distanciaKm"),
                        duracionMin = o.getInt("duracionMin"),
                        ruta = RutaSegura.calcular(origen, destino, hora)
                    ))
                }
                _viajes.value = list
                val maxId = list.maxOfOrNull { it.idViaje } ?: 0
                if (maxId >= idViaje.get()) idViaje.set(maxId)
            }

            if (root.has("solicitudes")) {
                val arr = root.getJSONArray("solicitudes")
                val list = mutableListOf<Solicitud>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Solicitud(
                        idSolicitud = o.getInt("idSolicitud"),
                        viajeId = o.getInt("viajeId"),
                        pasajeroId = o.getInt("pasajeroId"),
                        plazas = o.getInt("plazas"),
                        fecha = LocalDateTime.parse(o.getString("fecha")),
                        estado = EstadoSolicitud.valueOf(o.getString("estado")),
                        abordo = o.optBoolean("abordo", false)
                    ))
                }
                _solicitudes.value = list
                val maxId = list.maxOfOrNull { it.idSolicitud } ?: 0
                if (maxId >= idSolicitud.get()) idSolicitud.set(maxId)
            }

            if (root.has("pagos")) {
                val arr = root.getJSONArray("pagos")
                val list = mutableListOf<Pago>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Pago(
                        idPago = o.getInt("idPago"),
                        viajeId = o.getInt("viajeId"),
                        solicitudId = o.optInt("solicitudId", 0),
                        pasajeroId = o.getInt("pasajeroId"),
                        monto = o.getDouble("monto"),
                        estado = EstadoPago.valueOf(o.getString("estado")),
                        fecha = LocalDateTime.parse(o.optString("fecha", LocalDateTime.now().toString()))
                    ))
                }
                _pagos.value = list
                val maxId = list.maxOfOrNull { it.idPago } ?: 0
                if (maxId >= idPago.get()) idPago.set(maxId)
            }

            if (root.has("mensajes")) {
                val arr = root.getJSONArray("mensajes")
                val list = mutableListOf<Mensaje>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    list.add(Mensaje(
                        idMensaje = o.getInt("idMensaje"),
                        viajeId = o.getInt("viajeId"),
                        deId = o.getInt("deId"),
                        aId = o.getInt("aId"),
                        contenido = o.getString("contenido"),
                        hora = LocalDateTime.parse(o.getString("hora")),
                        leido = o.optBoolean("leido", false),
                        sistema = o.optBoolean("sistema", false)
                    ))
                }
                _mensajes.value = list
                val maxId = list.maxOfOrNull { it.idMensaje } ?: 0
                if (maxId >= idMensaje.get()) idMensaje.set(maxId)
            }

            if (root.has("incidencias")) {
                val arr = root.getJSONArray("incidencias")
                val list = mutableListOf<Incidencia>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val relId = o.optInt("relacionadoId", -1)
                    list.add(Incidencia(
                        idIncidencia = o.getInt("idIncidencia"),
                        viajeId = o.getInt("viajeId"),
                        reportaId = o.getInt("reportaId"),
                        relacionadoId = if (relId != -1) relId else null,
                        tipo = TipoIncidencia.valueOf(o.getString("tipo")),
                        descripcion = o.getString("descripcion"),
                        lat = o.optDouble("lat", 0.0),
                        lon = o.optDouble("lon", 0.0),
                        fecha = LocalDateTime.parse(o.getString("fecha")),
                        estado = EstadoIncidencia.valueOf(o.getString("estado"))
                    ))
                }
                _incidencias.value = list
                val maxId = list.maxOfOrNull { it.idIncidencia } ?: 0
                if (maxId >= idIncidencia.get()) idIncidencia.set(maxId)
            }

            val sId = root.optInt("sesionId", -1)
            if (sId != -1) {
                _sesionId.value = sId
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    // ---------------- Utilidades ----------------
    private fun <T> fallo(msg: String): Result<T> = Result.failure(IllegalArgumentException(msg))

    fun usuario(id: Int) = _usuarios.value.firstOrNull { it.idUsuario == id }
    fun viaje(id: Int) = _viajes.value.firstOrNull { it.idViaje == id }
    fun vehiculo(id: Int) = _vehiculos.value.firstOrNull { it.idVehiculo == id }
    fun nombreDe(id: Int) = usuario(id)?.nombre ?: "Usuario"

    private fun actualizarUsuario(id: Int, f: (Usuario) -> Usuario) {
        _usuarios.update { l -> l.map { if (it.idUsuario == id) f(it) else it } }
        guardarDatos()
    }

    private fun actualizarViaje(id: Int, f: (Viaje) -> Viaje) {
        _viajes.update { l -> l.map { if (it.idViaje == id) f(it) else it } }
        guardarDatos()
    }

    private fun actualizarSolicitud(id: Int, f: (Solicitud) -> Solicitud) {
        _solicitudes.update { l -> l.map { if (it.idSolicitud == id) f(it) else it } }
        guardarDatos()
    }

    fun actualizarFoto(id: Int, uriStr: String?): Result<Unit> = synchronized(lock) {
        actualizarUsuario(id) { it.copy(fotoUri = uriStr) }
        Result.success(Unit)
    }

    private fun notificar(usuarioId: Int, titulo: String, mensaje: String, guardar: Boolean = true) {
        val n = Notificacion(idAviso.incrementAndGet(), usuarioId, titulo, mensaje, LocalDateTime.now())
        if (guardar) _avisos.update { listOf(n) + it }
        _eventos.tryEmit(n)
    }

    private fun notificarAdmins(titulo: String, mensaje: String) =
        _usuarios.value.filter { it.rol == Rol.ADMIN }.forEach { notificar(it.idUsuario, titulo, mensaje) }

    private fun mensajeSistema(viajeId: Int, de: Int, a: Int, texto: String) {
        _mensajes.update { it + Mensaje(idMensaje.incrementAndGet(), viajeId, de, a, texto, LocalDateTime.now(), sistema = true) }
    }

    private fun norm(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase().trim()

    // ---------------- Registro, verificación y sesión (2.1) ----------------
    fun registrar(nombre: String, matricula: String, correo: String, pass: String, confirmar: String): Result<Usuario> = synchronized(lock) {
        val c = correo.trim().lowercase()
        val m = matricula.trim()
        val regexCorreo = Regex("^l(2[1-6])[0-9]{6}${Regex.escape(DOMINIO_ITZ)}$")
        val msg = when {
            nombre.trim().length < 5 -> "Escribe tu nombre completo"
            !m.matches(Regex("[0-9]{6,10}")) -> "El número de control o matrícula debe tener de 6 a 10 dígitos"
            !c.matches(regexCorreo) -> "El correo debe ser institucional (ej. l24090925$DOMINIO_ITZ, iniciando con l21..l26 seguido de 6 dígitos)"
            _usuarios.value.any { it.correoInstitucional == c } -> "Ese correo ya está registrado"
            _usuarios.value.any { it.matricula == m } -> "Ese número de control ya está registrado"
            pass.length < 6 -> "La contraseña debe tener al menos 6 caracteres"
            pass != confirmar -> "Las contraseñas no coinciden"
            else -> null
        }
        if (msg != null) return fallo(msg)
        val u = Usuario(idUsuario.incrementAndGet(), nombre.trim(), m, c, hash(c, pass))
        _usuarios.update { it + u }
        _sesionId.value = u.idUsuario
        guardarDatos()
        notificarAdmins("Cuenta por verificar", "${u.nombre} se registró y espera verificación institucional.")
        Result.success(u)
    }

    fun login(correo: String, pass: String): Result<Usuario> {
        val c = correo.trim().lowercase()
        val u = _usuarios.value.firstOrNull { it.correoInstitucional == c && it.passwordHash == hash(c, pass) }
            ?: return fallo("Correo o contraseña incorrectos")
        if (u.suspendido) return fallo("Tu cuenta está suspendida. Contacta a la administración del ITZ")
        _sesionId.value = u.idUsuario
        guardarDatos()
        return Result.success(u)
    }

    fun cerrarSesion() {
        _sesionId.value = null
        guardarDatos()
    }

    fun aprobarCuenta(id: Int) {
        actualizarUsuario(id) { it.copy(verificacion = EstadoVerificacion.APROBADA, motivoRechazo = "") }
        notificar(id, "Cuenta verificada", "Ya puedes buscar y publicar viajes.")
    }

    fun rechazarCuenta(id: Int, motivo: String) {
        actualizarUsuario(id) { it.copy(verificacion = EstadoVerificacion.RECHAZADA, motivoRechazo = motivo.trim().ifBlank { "Datos no coinciden con los registros del ITZ" }) }
        notificar(id, "Verificación rechazada", "Revisa y corrige tus datos para volver a enviarlos.")
    }

    /** Corrección de datos después de un rechazo (2.1: validaciones y correcciones). */
    fun reenviarVerificacion(id: Int, nombre: String, matricula: String): Result<Unit> = synchronized(lock) {
        val m = matricula.trim()
        if (nombre.trim().length < 5) return fallo("Escribe tu nombre completo")
        if (!m.matches(Regex("[0-9]{6,10}"))) return fallo("El número de control o matrícula debe tener de 6 a 10 dígitos")
        if (_usuarios.value.any { it.matricula == m && it.idUsuario != id }) return fallo("Ese número de control ya está registrado")
        actualizarUsuario(id) { it.copy(nombre = nombre.trim(), matricula = m, verificacion = EstadoVerificacion.PENDIENTE, motivoRechazo = "") }
        notificarAdmins("Cuenta por verificar", "${nombre.trim()} corrigió sus datos y espera verificación.")
        Result.success(Unit)
    }

    fun verificarDemo(id: Int): Result<Unit> {
        if (!MODO_DEMO) return fallo("La verificación la realiza la administración del ITZ")
        aprobarCuenta(id)
        return Result.success(Unit)
    }

    // ---------------- Recuperación de contraseña ----------------
    /** Devuelve el código. En producción se envía por correo y no se muestra en pantalla. */
    fun solicitarCodigo(correo: String): Result<String> {
        val c = correo.trim().lowercase()
        if (_usuarios.value.none { it.correoInstitucional == c }) return fallo("No encontramos una cuenta con ese correo")
        val codigo = (100000..999999).random().toString()
        synchronized(lock) { codigosRecuperacion[c] = codigo }
        return Result.success(codigo)
    }

    fun restablecerPassword(correo: String, codigo: String, nueva: String): Result<Unit> = synchronized(lock) {
        val c = correo.trim().lowercase()
        if (codigosRecuperacion[c] == null || codigosRecuperacion[c] != codigo.trim()) return fallo("El código no es válido")
        if (nueva.length < 6) return fallo("La contraseña debe tener al menos 6 caracteres")
        val u = _usuarios.value.first { it.correoInstitucional == c }
        actualizarUsuario(u.idUsuario) { it.copy(passwordHash = hash(c, nueva)) }
        codigosRecuperacion.remove(c)
        Result.success(Unit)
    }

    // ---------------- Perfil ----------------
    fun actualizarPerfil(
        id: Int, telefono: String, carrera: String, semestre: Int?, contactoNombre: String, contactoTel: String
    ): Result<Unit> {
        if (telefono.isNotBlank() && !telefono.trim().matches(Regex("[0-9]{10}"))) return fallo("El teléfono debe tener 10 dígitos")
        if (contactoTel.isNotBlank() && !contactoTel.trim().matches(Regex("[0-9]{10}"))) return fallo("El teléfono del contacto debe tener 10 dígitos")
        if (contactoTel.isNotBlank() && contactoNombre.isBlank()) return fallo("Escribe el nombre de tu contacto de emergencia")
        if (semestre != null && semestre !in 0..14) return fallo("El semestre debe estar entre 1 y 14")
        actualizarUsuario(id) {
            it.copy(
                telefono = telefono.trim(), carrera = carrera.trim(), semestre = semestre ?: 0,
                contactoEmergenciaNombre = contactoNombre.trim(), contactoEmergenciaTel = contactoTel.trim()
            )
        }
        return Result.success(Unit)
    }

    // ---------------- Conductores y vehículos ----------------
    private fun validarVehiculo(placas: String, modelo: String, color: String, capacidad: Int?): String? = when {
        placas.trim().length < 5 -> "Escribe las placas del vehículo"
        modelo.isBlank() -> "Escribe el modelo del vehículo"
        color.isBlank() -> "Escribe el color del vehículo"
        capacidad == null || capacidad !in 1..6 -> "Los asientos para pasajeros deben ser de 1 a 6"
        else -> null
    }

    fun registrarConductor(id: Int, licencia: String, placas: String, modelo: String, color: String, capacidad: Int?): Result<Unit> = synchronized(lock) {
        val u = usuario(id) ?: return fallo("Usuario no encontrado")
        if (!u.verificado) return fallo("Primero debe verificarse tu cuenta")
        if (licencia.trim().length < 5) return fallo("Escribe el número de licencia")
        validarVehiculo(placas, modelo, color, capacidad)?.let { return fallo(it) }
        _vehiculos.update { it + Vehiculo(idVehiculo.incrementAndGet(), id, placas.trim().uppercase(), modelo.trim(), color.trim(), capacidad!!) }
        actualizarUsuario(id) { it.copy(rol = Rol.CONDUCTOR, licencia = licencia.trim().uppercase(), documentosVerificados = false) }
        notificarAdmins("Conductor por validar", "${u.nombre} solicitó ser conductor. Revisa licencia y vehículo.")
        Result.success(Unit)
    }

    fun agregarVehiculo(id: Int, placas: String, modelo: String, color: String, capacidad: Int?): Result<Unit> = synchronized(lock) {
        val u = usuario(id) ?: return fallo("Usuario no encontrado")
        if (u.rol != Rol.CONDUCTOR) return fallo("Primero regístrate como conductor")
        validarVehiculo(placas, modelo, color, capacidad)?.let { return fallo(it) }
        if (_vehiculos.value.any { it.placas == placas.trim().uppercase() }) return fallo("Ya hay un vehículo con esas placas")
        _vehiculos.update { it + Vehiculo(idVehiculo.incrementAndGet(), id, placas.trim().uppercase(), modelo.trim(), color.trim(), capacidad!!) }
        Result.success(Unit)
    }

    fun vehiculosDe(id: Int) = _vehiculos.value.filter { it.conductorId == id }

    // ---------------- Publicar viaje (2.1 / 2.4) ----------------
    /** Aporte sugerido por plaza: (gasolina + casetas) entre conductor y pasajeros, redondeado a $5. */
    fun aporteSugerido(zona: String, plazas: Int, casetas: Double = 0.0): Double {
        val base = ZONAS[zona] ?: return 0.0
        val km = base.distanciaKm(ITZ)
        val gasto = km / RENDIMIENTO_KM_L * PRECIO_GASOLINA + casetas
        val porPersona = gasto / (plazas.coerceAtLeast(1) + 1)
        return maxOf(5.0, Math.round(porPersona / 5.0) * 5.0)
    }

    fun publicarViaje(
        conductorId: Int, vehiculoId: Int, zona: String, haciaItz: Boolean, punto: String,
        fecha: LocalDate, hora: LocalTime, plazas: Int?, aporte: Double?, accesible: Boolean, equipaje: Boolean
    ): Result<Viaje> = synchronized(lock) {
        val u = usuario(conductorId) ?: return fallo("Usuario no encontrado")
        if (!u.verificado) return fallo("Tu cuenta aún no está verificada")
        if (u.rol != Rol.CONDUCTOR) return fallo("Primero regístrate como conductor")
        if (!u.documentosVerificados) return fallo("Tus documentos aún no han sido validados")
        val v = vehiculo(vehiculoId)?.takeIf { it.conductorId == conductorId } ?: return fallo("Selecciona uno de tus vehículos")
        if (plazas == null || plazas !in 1..v.capacidadAsientos) return fallo("Las plazas deben ser de 1 a ${v.capacidadAsientos}")
        if (aporte == null || aporte <= 0.0) return fallo("Escribe un aporte por plaza mayor a cero")
        if (!LocalDateTime.of(fecha, hora).isAfter(LocalDateTime.now())) return fallo("La salida debe ser en una fecha y hora futuras")
        val base = ZONAS[zona] ?: return fallo("Selecciona una zona")
        val lugar = base.copy(nombre = punto.trim().ifBlank { base.nombre })
        val nuevo = nuevoViaje(
            conductorId, vehiculoId, zona, if (haciaItz) lugar else ITZ, if (haciaItz) ITZ else lugar,
            fecha, hora, plazas, aporte, accesible, equipaje
        )
        _viajes.update { it + nuevo }
        Result.success(nuevo)
    }

    // ---------------- Búsqueda (2.1 / 2.4) ----------------
    private fun coincide(consulta: String, p: GeoPunto, zona: String): Boolean {
        val q = norm(consulta)
        if (q.isEmpty()) return true
        if (p.nombre.startsWith("ITZ") && (q.contains("itz") || q.contains("tecnologico") || q.contains("instituto"))) return true
        return norm(p.nombre + " " + zona).contains(q)
    }

    fun buscar(
        origen: String, destino: String, fecha: LocalDate, hora: LocalTime?, plazas: Int,
        soloVerificados: Boolean, accesible: Boolean, equipaje: Boolean, calMin: Double, yoId: Int
    ): List<Viaje> {
        val us = _usuarios.value
        return _viajes.value.filter { v ->
            val c = us.firstOrNull { it.idUsuario == v.conductorId }
            c != null && !c.suspendido && v.estado == EstadoViaje.PROGRAMADO && v.conductorId != yoId &&
                v.fecha == fecha && (hora == null || !v.horaSalida.isBefore(hora)) &&
                v.plazasDisponibles >= plazas && v.salida.isAfter(LocalDateTime.now()) &&
                coincide(origen, v.origen, v.zona) && coincide(destino, v.destino, v.zona) &&
                (!soloVerificados || (c.verificado && c.documentosVerificados)) &&
                (!accesible || v.accesible) && (!equipaje || v.equipaje) &&
                c.calificacionProm >= calMin
        }.sortedBy { it.horaSalida }
    }

    // ---------------- Solicitud, respuesta y reserva (2.1) ----------------
    fun solicitarLugar(viajeId: Int, pasajeroId: Int, plazas: Int): Result<Solicitud> = synchronized(lock) {
        val p = usuario(pasajeroId) ?: return fallo("Usuario no encontrado")
        if (!p.verificado) return fallo("Tu cuenta aún no está verificada")
        val v = viaje(viajeId) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.PROGRAMADO) return fallo("Este viaje ya no admite solicitudes")
        if (v.conductorId == pasajeroId) return fallo("No puedes solicitar lugar en tu propio viaje")
        if (plazas < 1) return fallo("Elige al menos una plaza")
        if (plazas > v.plazasDisponibles) return fallo("Solo quedan ${v.plazasDisponibles} plazas disponibles")
        val ya = _solicitudes.value.any {
            it.viajeId == viajeId && it.pasajeroId == pasajeroId &&
                (it.estado == EstadoSolicitud.PENDIENTE || it.estado == EstadoSolicitud.ACEPTADA)
        }
        if (ya) return fallo("Ya tienes una solicitud para este viaje")
        val s = Solicitud(idSolicitud.incrementAndGet(), viajeId, pasajeroId, plazas, LocalDateTime.now(), EstadoSolicitud.PENDIENTE)
        _solicitudes.update { it + s }
        notificar(v.conductorId, "Nueva solicitud", "${p.nombre} solicitó $plazas ${if (plazas == 1) "lugar" else "lugares"} en tu viaje de las ${v.horaSalida}.")
        Result.success(s)
    }

    fun responderSolicitud(idSolicitud: Int, aceptar: Boolean): Result<Unit> = synchronized(lock) {
        val s = _solicitudes.value.firstOrNull { it.idSolicitud == idSolicitud } ?: return fallo("Solicitud no encontrada")
        val v = viaje(s.viajeId) ?: return fallo("Viaje no encontrado")
        if (s.estado != EstadoSolicitud.PENDIENTE) return fallo("La solicitud ya fue atendida")
        if (v.estado != EstadoViaje.PROGRAMADO) return fallo("El viaje ya no está programado")
        if (aceptar) {
            if (s.plazas > v.plazasDisponibles) return fallo("Ya no hay plazas suficientes para esta solicitud")
            actualizarViaje(v.idViaje) { it.copy(plazasDisponibles = it.plazasDisponibles - s.plazas) }
            actualizarSolicitud(idSolicitud) { it.copy(estado = EstadoSolicitud.ACEPTADA) }
            notificar(s.pasajeroId, "Reserva confirmada", "${nombreDe(v.conductorId)} aceptó tu solicitud. Salida: ${v.fecha} ${v.horaSalida}.")
            mensajeSistema(v.idViaje, v.conductorId, s.pasajeroId, "Reserva confirmada. Coordinen aquí el punto de encuentro.")
        } else {
            actualizarSolicitud(idSolicitud) { it.copy(estado = EstadoSolicitud.RECHAZADA) }
            notificar(s.pasajeroId, "Solicitud rechazada", "${nombreDe(v.conductorId)} no pudo aceptar tu solicitud. Puedes buscar otra opción.")
        }
        Result.success(Unit)
    }

    fun cancelarSolicitud(idSolicitud: Int): Result<Unit> = synchronized(lock) {
        val s = _solicitudes.value.firstOrNull { it.idSolicitud == idSolicitud } ?: return fallo("Solicitud no encontrada")
        val v = viaje(s.viajeId) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.PROGRAMADO) return fallo("El viaje ya inició o terminó")
        if (s.estado != EstadoSolicitud.PENDIENTE && s.estado != EstadoSolicitud.ACEPTADA) return fallo("La solicitud ya no está activa")
        if (s.estado == EstadoSolicitud.ACEPTADA) {
            actualizarViaje(v.idViaje) { it.copy(plazasDisponibles = minOf(it.plazasOfrecidas, it.plazasDisponibles + s.plazas)) }
            mensajeSistema(v.idViaje, s.pasajeroId, v.conductorId, "El pasajero canceló su reserva.")
        }
        actualizarSolicitud(idSolicitud) { it.copy(estado = EstadoSolicitud.CANCELADA) }
        notificar(v.conductorId, "Reserva cancelada", "${nombreDe(s.pasajeroId)} canceló su lugar en tu viaje de las ${v.horaSalida}.")
        Result.success(Unit)
    }

    fun cancelarViaje(idViaje: Int): Result<Unit> = synchronized(lock) {
        val v = viaje(idViaje) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.PROGRAMADO) return fallo("Solo se pueden cancelar viajes programados")
        val afectadas = _solicitudes.value.filter {
            it.viajeId == idViaje && (it.estado == EstadoSolicitud.PENDIENTE || it.estado == EstadoSolicitud.ACEPTADA)
        }
        afectadas.filter { it.estado == EstadoSolicitud.ACEPTADA }
            .forEach { mensajeSistema(idViaje, v.conductorId, it.pasajeroId, "El conductor canceló el viaje.") }
        _solicitudes.update { l -> l.map { if (it in afectadas) it.copy(estado = EstadoSolicitud.CANCELADA) else it } }
        actualizarViaje(idViaje) { it.copy(estado = EstadoViaje.CANCELADO) }
        afectadas.forEach { notificar(it.pasajeroId, "Viaje cancelado", "${nombreDe(v.conductorId)} canceló el viaje de las ${v.horaSalida}.") }
        Result.success(Unit)
    }

    // ---------------- Realización del recorrido: abordaje, ruta y descenso ----------------
    fun iniciarViaje(idViaje: Int): Result<Unit> = synchronized(lock) {
        val v = viaje(idViaje) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.PROGRAMADO) return fallo("El viaje no está programado")
        val aceptadas = _solicitudes.value.filter { it.viajeId == idViaje && it.estado == EstadoSolicitud.ACEPTADA }
        if (aceptadas.isEmpty()) return fallo("Aún no tienes pasajeros con reserva confirmada")
        actualizarViaje(idViaje) { it.copy(estado = EstadoViaje.EN_CURSO, fase = FaseViaje.ABORDAJE) }
        aceptadas.forEach { notificar(it.pasajeroId, "Es hora de abordar", "${nombreDe(v.conductorId)} inició el viaje. Preséntate en el punto de encuentro.") }
        Result.success(Unit)
    }

    fun marcarAbordaje(idSolicitud: Int, abordo: Boolean): Result<Unit> = synchronized(lock) {
        val s = _solicitudes.value.firstOrNull { it.idSolicitud == idSolicitud } ?: return fallo("Solicitud no encontrada")
        val v = viaje(s.viajeId) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.EN_CURSO || v.fase != FaseViaje.ABORDAJE) return fallo("El abordaje ya no está abierto")
        if (s.estado != EstadoSolicitud.ACEPTADA) return fallo("La reserva no está confirmada")
        actualizarSolicitud(idSolicitud) { it.copy(abordo = abordo) }
        Result.success(Unit)
    }

    fun iniciarRecorrido(idViaje: Int): Result<Unit> = synchronized(lock) {
        val v = viaje(idViaje) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.EN_CURSO || v.fase != FaseViaje.ABORDAJE) return fallo("El viaje no está en abordaje")
        if (_solicitudes.value.none { it.viajeId == idViaje && it.estado == EstadoSolicitud.ACEPTADA && it.abordo })
            return fallo("Marca al menos un pasajero como abordado")
        actualizarViaje(idViaje) { it.copy(fase = FaseViaje.EN_RUTA) }
        Result.success(Unit)
    }

    /** Descenso: cierra el viaje, genera los aportes de quienes abordaron y actualiza contadores. */
    fun finalizarViaje(idViaje: Int): Result<Unit> = synchronized(lock) {
        val v = viaje(idViaje) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.EN_CURSO || v.fase != FaseViaje.EN_RUTA) return fallo("El viaje no está en ruta")
        val abordaron = _solicitudes.value.filter { it.viajeId == idViaje && it.estado == EstadoSolicitud.ACEPTADA && it.abordo }
        abordaron.forEach { s ->
            val p = Pago(idPago.incrementAndGet(), idViaje, s.idSolicitud, s.pasajeroId, v.aportePorPlaza * s.plazas, EstadoPago.PENDIENTE, LocalDateTime.now())
            _pagos.update { it + p }
            actualizarUsuario(s.pasajeroId) { it.copy(viajesRealizados = it.viajesRealizados + 1) }
            notificar(s.pasajeroId, "Viaje finalizado", "Tu aporte es de ${"%.2f".format(p.monto)} MXN. Califica tu experiencia.")
        }
        actualizarUsuario(v.conductorId) { it.copy(viajesRealizados = it.viajesRealizados + 1) }
        actualizarViaje(idViaje) { it.copy(estado = EstadoViaje.FINALIZADO, fase = null) }
        Result.success(Unit)
    }

    fun confirmarPago(idPago: Int) {
        _pagos.update { l -> l.map { if (it.idPago == idPago) it.copy(estado = EstadoPago.CONFIRMADO) else it } }
    }

    // ---------------- Calificaciones ----------------
    fun yaCalifico(viajeId: Int, de: Int, a: Int) =
        _calificaciones.value.any { it.viajeId == viajeId && it.deUsuarioId == de && it.aUsuarioId == a }

    fun calificar(viajeId: Int, de: Int, a: Int, puntos: Int, comentario: String): Result<Unit> = synchronized(lock) {
        val v = viaje(viajeId) ?: return fallo("Viaje no encontrado")
        if (v.estado != EstadoViaje.FINALIZADO) return fallo("Solo se puede calificar un viaje terminado")
        val participantes = setOf(v.conductorId) + _solicitudes.value
            .filter { it.viajeId == viajeId && it.estado == EstadoSolicitud.ACEPTADA && it.abordo }.map { it.pasajeroId }
        if (de !in participantes || a !in participantes || de == a) return fallo("Solo los participantes del viaje pueden calificarse")
        if (puntos !in 1..5) return fallo("Elige de 1 a 5 estrellas")
        if (yaCalifico(viajeId, de, a)) return fallo("Ya calificaste a este usuario en este viaje")
        _calificaciones.update { it + Calificacion(viajeId, de, a, puntos, comentario.trim()) }
        actualizarUsuario(a) {
            val n = it.numCalificaciones + 1
            it.copy(calificacionProm = (it.calificacionProm * it.numCalificaciones + puntos) / n, numCalificaciones = n)
        }
        Result.success(Unit)
    }

    // ---------------- Chat y avisos (2.4) ----------------
    fun puedeChatear(viajeId: Int, a: Int, b: Int): Boolean {
        val v = viaje(viajeId) ?: return false
        if (v.estado == EstadoViaje.CANCELADO) return false
        val pas = if (v.conductorId == a) b else if (v.conductorId == b) a else return false
        return _solicitudes.value.any {
            it.viajeId == viajeId && it.pasajeroId == pas && it.estado == EstadoSolicitud.ACEPTADA
        }
    }

    fun mensajesEntre(viajeId: Int, a: Int, b: Int) = _mensajes.value.filter {
        it.viajeId == viajeId && ((it.deId == a && it.aId == b) || (it.deId == b && it.aId == a))
    }.sortedBy { it.idMensaje }

    fun enviarMensaje(viajeId: Int, de: Int, a: Int, texto: String): Result<Unit> = synchronized(lock) {
        val t = texto.trim()
        if (t.isEmpty()) return fallo("Escribe un mensaje")
        if (t.length > 500) return fallo("El mensaje es demasiado largo (máximo 500 caracteres)")
        if (!puedeChatear(viajeId, de, a)) return fallo("El chat se habilita cuando existe una reserva confirmada")
        _mensajes.update { it + Mensaje(idMensaje.incrementAndGet(), viajeId, de, a, t, LocalDateTime.now()) }
        notificar(a, "Mensaje de ${nombreDe(de)}", t, guardar = false)
        Result.success(Unit)
    }

    fun marcarLeidos(viajeId: Int, yo: Int, otro: Int) {
        _mensajes.update { l -> l.map { if (it.viajeId == viajeId && it.aId == yo && it.deId == otro && !it.leido) it.copy(leido = true) else it } }
    }

    fun conversaciones(userId: Int): List<Conversacion> {
        val pares = LinkedHashSet<Pair<Int, Int>>()
        for (v in _viajes.value) {
            if (v.estado == EstadoViaje.CANCELADO) continue
            val aceptadas = _solicitudes.value.filter { it.viajeId == v.idViaje && it.estado == EstadoSolicitud.ACEPTADA }
            if (v.conductorId == userId) aceptadas.forEach { pares.add(v.idViaje to it.pasajeroId) }
            else if (aceptadas.any { it.pasajeroId == userId }) pares.add(v.idViaje to v.conductorId)
        }
        return pares.map { (vid, otro) ->
            val msgs = mensajesEntre(vid, userId, otro)
            Conversacion(vid, otro, msgs.lastOrNull(), msgs.count { it.aId == userId && !it.leido })
        }.sortedByDescending { it.ultimo?.hora ?: LocalDateTime.MIN }
    }

    fun marcarAvisosLeidos(userId: Int) {
        _avisos.update { l -> l.map { if (it.usuarioId == userId && !it.leida) it.copy(leida = true) else it } }
    }

    // ---------------- Incidencias y SOS (2.1: supervisión) ----------------
    fun emitirSOS(usuarioId: Int, viajeId: Int, lat: Double, lon: Double) {
        _incidencias.update {
            it + Incidencia(idIncidencia.incrementAndGet(), viajeId, usuarioId, null, TipoIncidencia.SOS,
                "Alerta de emergencia activada durante el viaje", lat, lon, LocalDateTime.now())
        }
        notificarAdmins("ALERTA SOS", "${nombreDe(usuarioId)} activó el botón de emergencia en el viaje #$viajeId.")
    }

    fun reportarIncidencia(reportaId: Int, viajeId: Int, relacionadoId: Int?, tipo: TipoIncidencia, descripcion: String): Result<Unit> {
        if (descripcion.trim().length < 10) return fallo("Describe la incidencia con más detalle")
        _incidencias.update {
            it + Incidencia(idIncidencia.incrementAndGet(), viajeId, reportaId, relacionadoId, tipo,
                descripcion.trim(), null, null, LocalDateTime.now())
        }
        notificarAdmins("Nueva incidencia", "${nombreDe(reportaId)} reportó: ${tipo.etiqueta}.")
        return Result.success(Unit)
    }

    fun atenderIncidencia(id: Int) {
        _incidencias.update { l -> l.map { if (it.idIncidencia == id) it.copy(estado = EstadoIncidencia.ATENDIDA) else it } }
    }

    // ---------------- Administración ----------------
    fun validarDocumentos(id: Int) {
        actualizarUsuario(id) { it.copy(documentosVerificados = true) }
        notificar(id, "Documentos validados", "Ya puedes publicar viajes como conductor.")
    }

    fun suspender(id: Int, suspender: Boolean) = actualizarUsuario(id) { it.copy(suspendido = suspender) }

    fun reporte(): ReporteUso {
        val califs = _calificaciones.value
        return ReporteUso(
            usuarios = _usuarios.value.count { it.rol != Rol.ADMIN },
            conductores = _usuarios.value.count { it.rol == Rol.CONDUCTOR },
            cuentasPendientes = _usuarios.value.count { it.verificacion == EstadoVerificacion.PENDIENTE },
            viajesPublicados = _viajes.value.size,
            viajesFinalizados = _viajes.value.count { it.estado == EstadoViaje.FINALIZADO },
            solicitudes = _solicitudes.value.size,
            calificacionGlobal = if (califs.isEmpty()) 0.0 else califs.map { it.puntuacion }.average(),
            incidenciasPendientes = _incidencias.value.count { it.estado == EstadoIncidencia.PENDIENTE }
        )
    }
}
