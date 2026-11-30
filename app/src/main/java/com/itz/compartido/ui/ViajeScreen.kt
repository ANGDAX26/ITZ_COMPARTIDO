package com.itz.compartido.ui

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.itz.compartido.Acciones
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.*
import kotlinx.coroutines.delay
import kotlin.math.floor

/**
 * Mapa simulado: dibuja la ruta sugerida y la posición del vehículo.
 * Se reemplaza por Google Maps / OpenStreetMap en la fase de integración.
 */
@Composable
fun MapaSimulado(
    ruta: RutaSegura,
    progreso: Float,
    origen: String = "",
    destino: String = "",
    origenPunto: GeoPunto? = null,
    destinoPunto: GeoPunto? = null,
    modifier: Modifier = Modifier
) {
    val ctx = LocalContext.current
    var zoomLevel by remember { mutableStateOf(1.0f) }

    val oPunto = origenPunto ?: ItzRepository.ZONAS[origen] ?: GeoPunto(18.6537, -99.1840, origen.ifBlank { "Origen" })
    val dPunto = destinoPunto ?: ItzRepository.ITZ

    val colorRuta = when (ruta.nivelRiesgo) {
        NivelRiesgo.BAJO -> Color(0xFF4285F4)
        NivelRiesgo.MEDIO -> Color(0xFFFBBC05)
        NivelRiesgo.ALTO -> Color(0xFFEA4335)
    }

    Card(
        modifier = modifier.fillMaxWidth().height(260.dp),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Box(Modifier.fillMaxSize()) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                drawRect(Color(0xFFE8EAED), size = size)

                drawCircle(Color(0xFFC8E6C9), radius = w * 0.25f, center = Offset(w * 0.2f, h * 0.3f))
                drawCircle(Color(0xFFC8E6C9), radius = w * 0.3f, center = Offset(w * 0.85f, h * 0.75f))

                val riverPath = Path().apply {
                    moveTo(0f, h * 0.1f)
                    cubicTo(w * 0.3f, h * 0.2f, w * 0.4f, h * 0.6f, w, h * 0.85f)
                    lineTo(w, h * 0.9f)
                    cubicTo(w * 0.4f, h * 0.65f, w * 0.3f, h * 0.25f, 0f, h * 0.15f)
                    close()
                }
                drawPath(riverPath, Color(0xFF90CAF9))

                for (i in 1..8) {
                    drawLine(Color.White, Offset(w * i / 9f, 0f), Offset(w * i / 9f, h), strokeWidth = 5f * zoomLevel)
                    drawLine(Color.White, Offset(0f, h * i / 9f), Offset(w, h * i / 9f), strokeWidth = 5f * zoomLevel)
                }

                val pts = ruta.puntosGPS.map { Offset(it.first * w, it.second * h) }
                val path = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    pts.drop(1).forEach { lineTo(it.x, it.y) }
                }

                drawPath(path, Color(0xFF1565C0), style = Stroke(width = 16f * zoomLevel, cap = StrokeCap.Round))
                drawPath(path, colorRuta, style = Stroke(width = 10f * zoomLevel, cap = StrokeCap.Round))

                val pStart = pts.first()
                drawCircle(Color(0xFF34A853), radius = 18f * zoomLevel, center = pStart)
                drawCircle(Color.White, radius = 8f * zoomLevel, center = pStart)

                val pEnd = pts.last()
                drawCircle(Color(0xFFEA4335), radius = 18f * zoomLevel, center = pEnd)
                drawCircle(Color.White, radius = 8f * zoomLevel, center = pEnd)

                val pos = progreso.coerceIn(0f, 1f) * (pts.size - 1)
                val idx = floor(pos).toInt().coerceAtMost(pts.size - 2)
                val frac = pos - idx
                val a = pts[idx]
                val b = pts[idx + 1]
                val car = Offset(a.x + (b.x - a.x) * frac, a.y + (b.y - a.y) * frac)

                drawCircle(Color(0x444285F4), radius = 32f * zoomLevel, center = car)
                drawCircle(Color.White, radius = 22f * zoomLevel, center = car)
                drawCircle(Color(0xFF111111), radius = 16f * zoomLevel, center = car)
            }

            Surface(
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                shape = androidx.compose.foundation.shape.CircleShape,
                color = Color.White.copy(alpha = 0.95f),
                shadowElevation = 2.dp
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Place, contentDescription = null, tint = Color(0xFFEA4335), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Google Maps · Ruta ITZ", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Column(
                modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SmallFloatingActionButton(
                    onClick = { zoomLevel = (zoomLevel + 0.2f).coerceAtMost(1.8f) },
                    containerColor = Color.White,
                    contentColor = Color.DarkGray,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom +")
                }
                SmallFloatingActionButton(
                    onClick = { zoomLevel = (zoomLevel - 0.2f).coerceAtLeast(0.6f) },
                    containerColor = Color.White,
                    contentColor = Color.DarkGray,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom -")
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (origen.isNotBlank()) {
                    Surface(shape = MaterialTheme.shapes.extraSmall, color = Color.White.copy(alpha = 0.9f)) {
                        Text("🟢 Salida: $origen", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                if (destino.isNotBlank()) {
                    Surface(shape = MaterialTheme.shapes.extraSmall, color = Color.White.copy(alpha = 0.9f)) {
                        Text("🔴 Llegada: $destino", Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Button(
                onClick = {
                    val uri = Uri.parse("https://www.google.com/maps/dir/?api=1&origin=${oPunto.lat},${oPunto.lon}&destination=${dPunto.lat},${dPunto.lon}")
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.google.android.apps.maps") }
                    try {
                        ctx.startActivity(intent)
                    } catch (_: Exception) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }
                },
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).height(34.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4285F4))
            ) {
                Icon(Icons.Filled.Navigation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Abrir Google Maps", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

/** Mapa y seguimiento del viaje: abordaje, desplazamiento (GPS simulado), descenso, aportes y calificaciones. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ViajeScreen(idViaje: Int, acc: Acciones) {
    val yo = usuarioActual() ?: return
    val ctx = LocalContext.current
    val viajes by ItzRepository.viajes.collectAsState()
    val solicitudes by ItzRepository.solicitudes.collectAsState()
    val usuarios by ItzRepository.usuarios.collectAsState()
    val vehiculos by ItzRepository.vehiculos.collectAsState()
    val pagos by ItzRepository.pagos.collectAsState()
    val viaje = viajes.firstOrNull { it.idViaje == idViaje }

    var progreso by remember(idViaje) { mutableFloatStateOf(0f) }
    var confirmarSOS by remember { mutableStateOf(false) }
    var reportar by remember { mutableStateOf(false) }
    var mensaje by remember { mutableStateOf<String?>(null) }
    val estado = viaje?.estado
    val fase = viaje?.fase

    // Simulación de GPS: solo avanza cuando el vehículo va en ruta
    LaunchedEffect(estado, fase) {
        if (estado == EstadoViaje.EN_CURSO && fase == FaseViaje.EN_RUTA) {
            while (progreso < 1f) {
                delay(1000)
                progreso = minOf(1f, progreso + 0.02f)
            }
        }
        if (estado == EstadoViaje.FINALIZADO) progreso = 1f
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Seguimiento del viaje") }, navigationIcon = {
            IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") }
        })
    }) { pad ->
        if (viaje == null) { Box(Modifier.padding(pad)) { Vacio("Viaje no encontrado") }; return@Scaffold }
        val esConductor = viaje.conductorId == yo.idUsuario
        val aceptadas = solicitudes.filter { it.viajeId == idViaje && it.estado == EstadoSolicitud.ACEPTADA }
        val miSolicitud = aceptadas.firstOrNull { it.pasajeroId == yo.idUsuario }
        if (!esConductor && miSolicitud == null) {
            Box(Modifier.padding(pad)) { Vacio("La ubicación del viaje solo está disponible para sus participantes") }
            return@Scaffold
        }
        val conductor = usuarios.firstOrNull { it.idUsuario == viaje.conductorId }
        val vehiculo = vehiculos.firstOrNull { it.idVehiculo == viaje.vehiculoId }
        val abordados = aceptadas.filter { it.abordo }
        val lat = viaje.origen.lat + (viaje.destino.lat - viaje.origen.lat) * progreso
        val lon = viaje.origen.lon + (viaje.destino.lon - viaje.origen.lon) * progreso

        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("${viaje.origen.nombre} → ${viaje.destino.nombre}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text("${viaje.fecha.largo()} · salida ${viaje.horaSalida.hhmm()}", style = MaterialTheme.typography.bodySmall)

            // Fases del recorrido (2.1)
            val etapa = when {
                estado == EstadoViaje.FINALIZADO -> 3
                estado == EstadoViaje.EN_CURSO && fase == FaseViaje.EN_RUTA -> 2
                estado == EstadoViaje.EN_CURSO -> 1
                else -> 0
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Programado", "Abordaje", "En ruta", "Descenso").forEachIndexed { i, t ->
                    FilterChip(selected = i == etapa, onClick = {}, label = { Text(t, style = MaterialTheme.typography.labelSmall) })
                }
            }

            MapaSimulado(viaje.ruta, progreso, viaje.origen.nombre, viaje.destino.nombre, origenPunto = viaje.origen, destinoPunto = viaje.destino)
            Text(
                when {
                    estado == EstadoViaje.EN_CURSO && fase == FaseViaje.EN_RUTA ->
                        "Ubicación compartida con los participantes · actualizada hace 1 s · ${(progreso * 100).toInt()}% (posición simulada)"
                    estado == EstadoViaje.EN_CURSO -> "La ubicación se comparte cuando inicia el recorrido"
                    estado == EstadoViaje.FINALIZADO -> "Trayecto concluido"
                    else -> "La ruta se activará cuando el conductor inicie el viaje"
                },
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Dato("${viaje.duracionMin} min", "Tiempo estimado")
                Dato("${"%.0f".format(viaje.distanciaKm)} km", "Distancia")
                Dato(viaje.ruta.nivelRiesgo.name.lowercase().replaceFirstChar { it.uppercase() }, "Riesgo de ruta")
            }

            Card(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(conductor, tam = 48)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(conductor?.nombre ?: "", fontWeight = FontWeight.Bold)
                        Text("★ ${conductor?.calificacionTxt() ?: ""} (${conductor?.viajesRealizados ?: 0} viajes)", style = MaterialTheme.typography.bodySmall)
                        Text("${vehiculo?.descripcion ?: ""} · ${vehiculo?.placas ?: ""}", style = MaterialTheme.typography.bodySmall)
                        Text("${viaje.plazasDisponibles} plazas libres", style = MaterialTheme.typography.bodySmall)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Salida: ${viaje.horaSalida.hhmm()}", style = MaterialTheme.typography.labelMedium)
                        Text("Llegada est.: ${viaje.llegadaEstimada.hhmm()}", style = MaterialTheme.typography.labelMedium)
                        InsigniaVerificado()
                    }
                }
            }

            mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            // ----- Acciones del conductor según la fase -----
            if (esConductor) {
                when {
                    estado == EstadoViaje.PROGRAMADO -> Button(onClick = {
                        ItzRepository.iniciarViaje(idViaje).onFailure { mensaje = it.message }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Iniciar viaje (abrir abordaje)") }

                    estado == EstadoViaje.EN_CURSO && fase == FaseViaje.ABORDAJE -> {
                        Titulo("Abordaje")
                        aceptadas.forEach { s ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(ItzRepository.nombreDe(s.pasajeroId), fontWeight = FontWeight.SemiBold)
                                    Text("${s.plazas} ${if (s.plazas == 1) "plaza" else "plazas"}", style = MaterialTheme.typography.bodySmall)
                                }
                                Text(if (s.abordo) "Abordó" else "Pendiente", style = MaterialTheme.typography.labelMedium)
                                Switch(checked = s.abordo, onCheckedChange = { ItzRepository.marcarAbordaje(s.idSolicitud, it).onFailure { e -> mensaje = e.message } })
                            }
                        }
                        Button(onClick = {
                            ItzRepository.iniciarRecorrido(idViaje).onFailure { mensaje = it.message }
                        }, modifier = Modifier.fillMaxWidth()) { Text("Iniciar recorrido") }
                    }

                    estado == EstadoViaje.EN_CURSO && fase == FaseViaje.EN_RUTA -> Button(onClick = {
                        ItzRepository.finalizarViaje(idViaje).onFailure { mensaje = it.message }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Llegamos · Finalizar (descenso)") }
                }
            } else {
                if (estado == EstadoViaje.EN_CURSO && fase == FaseViaje.ABORDAJE)
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Text(
                            if (miSolicitud?.abordo == true) "Tu abordaje fue confirmado. Pronto iniciará el recorrido."
                            else "Es hora de abordar. El conductor confirmará tu abordaje.",
                            Modifier.padding(12.dp)
                        )
                    }
                if (estado == EstadoViaje.PROGRAMADO)
                    Text("El conductor aún no inicia el viaje. Puedes coordinar el punto de encuentro por chat.", style = MaterialTheme.typography.bodySmall)
            }
            if (estado == EstadoViaje.PROGRAMADO || estado == EstadoViaje.EN_CURSO) {
                val otro = if (esConductor) aceptadas.firstOrNull()?.pasajeroId else viaje.conductorId
                if (otro != null) OutlinedButton(onClick = { acc.abrirChat(idViaje, otro) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Chat, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (esConductor && aceptadas.size > 1) "Abrir chat con ${ItzRepository.nombreDe(otro)}" else "Abrir chat")
                }
            }

            // ----- SOS e información de emergencia -----
            if (estado == EstadoViaje.EN_CURSO) {
                Button(
                    onClick = { confirmarSOS = true },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                ) {
                    Icon(Icons.Filled.Warning, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("SOS · Emergencia", fontWeight = FontWeight.Bold)
                }
                Text(
                    if (yo.contactoEmergenciaTel.isNotBlank()) "Contacto de emergencia: ${yo.contactoEmergenciaNombre} · ${yo.contactoEmergenciaTel}"
                    else "No tienes contacto de emergencia. Agrégalo en tu perfil.",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            // ----- Cierre: aportes, calificaciones, incidencias -----
            if (estado == EstadoViaje.FINALIZADO) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Titulo("Apoyo económico del viaje")
                        val delViaje = pagos.filter { it.viajeId == idViaje }
                        val visibles = if (esConductor) delViaje else delViaje.filter { it.pasajeroId == yo.idUsuario }
                        if (visibles.isEmpty()) Text("No hay aportes por registrar (nadie abordó).")
                        visibles.forEach { p ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(if (esConductor) ItzRepository.nombreDe(p.pasajeroId) else "Tu aporte", fontWeight = FontWeight.SemiBold)
                                    Text(p.monto.mxn() + if (p.estado == EstadoPago.CONFIRMADO) " · confirmado" else " · pendiente", style = MaterialTheme.typography.bodySmall)
                                }
                                if (esConductor && p.estado == EstadoPago.PENDIENTE)
                                    TextButton(onClick = { ItzRepository.confirmarPago(p.idPago) }) { Text("Recibido") }
                            }
                        }
                        Text("Es un apoyo para gastos compartidos; el pago se acuerda entre los usuarios.", style = MaterialTheme.typography.bodySmall)
                    }
                }
                val aCalificar: List<Usuario> =
                    if (esConductor) abordados.mapNotNull { s -> usuarios.firstOrNull { it.idUsuario == s.pasajeroId } }
                    else if (miSolicitud?.abordo == true) listOfNotNull(conductor) else emptyList()
                aCalificar.forEach { u -> CalificarCard(idViaje, yo.idUsuario, u) }
                OutlinedButton(onClick = { reportar = true }, modifier = Modifier.fillMaxWidth()) { Text("Reportar una incidencia") }
            }
        }

        if (confirmarSOS) {
            AlertDialog(
                onDismissRequest = { confirmarSOS = false },
                title = { Text("¿Enviar alerta de emergencia?") },
                text = {
                    Text(
                        "Se avisará a la administración del ITZ" +
                            if (yo.contactoEmergenciaTel.isNotBlank()) " y se abrirá un mensaje para ${yo.contactoEmergenciaNombre} (${yo.contactoEmergenciaTel}) con tu ubicación."
                            else ". No tienes contacto de emergencia configurado, así que no se enviará mensaje a nadie más."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            confirmarSOS = false
                            ItzRepository.emitirSOS(yo.idUsuario, idViaje, lat, lon)
                            if (yo.contactoEmergenciaTel.isNotBlank()) {
                                val cuerpo = "ALERTA ITZ-Compartido: ${yo.nombre} necesita ayuda en el viaje " +
                                    "${viaje.origen.nombre} a ${viaje.destino.nombre}. Ubicación: https://maps.google.com/?q=$lat,$lon"
                                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${yo.contactoEmergenciaTel}")).putExtra("sms_body", cuerpo)
                                try { ctx.startActivity(intent) } catch (e: ActivityNotFoundException) { }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                    ) { Text("Enviar SOS") }
                },
                dismissButton = { TextButton(onClick = { confirmarSOS = false }) { Text("Cancelar") } }
            )
        }
        if (reportar) ReportarDialog(yo.idUsuario, idViaje, if (esConductor) null else viaje.conductorId) { reportar = false }
    }
}

@Composable
private fun Dato(valor: String, etiqueta: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        Text(etiqueta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CalificarCard(viajeId: Int, yoId: Int, a: Usuario) {
    val calificaciones by ItzRepository.calificaciones.collectAsState()
    val ya = calificaciones.any { it.viajeId == viajeId && it.deUsuarioId == yoId && it.aUsuarioId == a.idUsuario }
    var puntos by remember { mutableIntStateOf(0) }
    var comentario by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Titulo("Calificar a ${a.nombre}")
            if (ya) {
                Text("Gracias por tu calificación")
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    (1..5).forEach { i ->
                        IconButton(onClick = { puntos = i }) {
                            Icon(Icons.Filled.Star, contentDescription = "$i estrellas", tint = if (i <= puntos) Color(0xFFF2B705) else Color(0xFFBDBDBD))
                        }
                    }
                }
                OutlinedTextField(comentario, { comentario = it }, label = { Text("Comentario (opcional)") }, modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    ItzRepository.calificar(viajeId, yoId, a.idUsuario, puntos, comentario).onFailure { error = it.message }
                }) { Text("Enviar calificación") }
            }
        }
    }
}

@Composable
private fun ReportarDialog(yoId: Int, viajeId: Int, relacionadoId: Int?, onCerrar: () -> Unit) {
    var tipo by remember { mutableStateOf(TipoIncidencia.SEGURIDAD) }
    var texto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var enviado by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Reportar incidencia") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (enviado) Text("Gracias. La administración revisará tu reporte.")
                else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(tipo == TipoIncidencia.SEGURIDAD, { tipo = TipoIncidencia.SEGURIDAD }, label = { Text("Seguridad") })
                        FilterChip(tipo == TipoIncidencia.FUNCIONAMIENTO, { tipo = TipoIncidencia.FUNCIONAMIENTO }, label = { Text("App") })
                    }
                    OutlinedTextField(texto, { texto = it }, label = { Text("Describe lo ocurrido") }, modifier = Modifier.fillMaxWidth())
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            if (enviado) TextButton(onClick = onCerrar) { Text("Cerrar") }
            else TextButton(onClick = {
                ItzRepository.reportarIncidencia(yoId, viajeId, relacionadoId, tipo, texto).onSuccess { enviado = true }.onFailure { error = it.message }
            }) { Text("Enviar") }
        },
        dismissButton = { if (!enviado) TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}
