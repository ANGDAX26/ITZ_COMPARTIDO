package com.itz.compartido.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itz.compartido.Acciones
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.*

/** Detalle del viaje: información, mapa con la ruta, selector de plazas y botón Reservar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleViajeScreen(idViaje: Int, acc: Acciones) {
    val yo = usuarioActual() ?: return
    val ctx = LocalContext.current
    val viajes by ItzRepository.viajes.collectAsState()
    val solicitudes by ItzRepository.solicitudes.collectAsState()
    val usuarios by ItzRepository.usuarios.collectAsState()
    val vehiculos by ItzRepository.vehiculos.collectAsState()
    val v = viajes.firstOrNull { it.idViaje == idViaje }
    var plazas by remember { mutableIntStateOf(1) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Detalle del viaje") },
            navigationIcon = { IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") } },
            actions = {
                if (v != null) IconButton(onClick = {
                    val texto = "ITZ-Compartido: ${v.origen.nombre} → ${v.destino.nombre}, ${v.fecha.largo()} ${v.horaSalida.hhmm()}. Aporte ${v.aportePorPlaza.mxn()} por plaza."
                    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, texto), "Compartir viaje"))
                }) { Icon(Icons.Filled.Share, contentDescription = "Compartir") }
            }
        )
    }) { pad ->
        if (v == null) { Box(Modifier.padding(pad)) { Vacio("Viaje no encontrado") }; return@Scaffold }
        val conductor = usuarios.firstOrNull { it.idUsuario == v.conductorId }
        val vehiculo = vehiculos.firstOrNull { it.idVehiculo == v.vehiculoId }
        val activa = solicitudes.firstOrNull {
            it.viajeId == idViaje && it.pasajeroId == yo.idUsuario &&
                (it.estado == EstadoSolicitud.PENDIENTE || it.estado == EstadoSolicitud.ACEPTADA)
        }
        val maxPlazas = maxOf(1, v.plazasDisponibles)
        if (plazas > maxPlazas) plazas = maxPlazas

        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row {
                        Text(v.fecha.largo().uppercase(), color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Text("${v.duracionMin} min", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelMedium)
                    }
                    Text(v.horaSalida.hhmm(), color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
                    Text("● ${v.origen.nombre}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("● ${v.destino.nombre}", color = Color.White, fontWeight = FontWeight.SemiBold)
                    Text("${"%.0f".format(v.distanciaKm)} km aprox.", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodySmall)
                }
            }
            MapaSimulado(v.ruta, 0f, origen = v.origen.nombre, destino = v.destino.nombre, origenPunto = v.origen, destinoPunto = v.destino)

            Card(Modifier.fillMaxWidth().clickable { acc.abrirUsuario(v.conductorId) }) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(conductor, 48)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(conductor?.nombre ?: "", fontWeight = FontWeight.Bold)
                        Text(listOfNotNull(conductor?.carrera?.takeIf { it.isNotBlank() }, conductor?.semestre?.takeIf { it > 0 }?.let { "${it}.º semestre" }).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            InsigniaVerificado()
                            Text("★ ${conductor?.calificacionTxt() ?: ""}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Icon(Icons.Filled.ArrowForward, contentDescription = "Ver perfil")
                }
            }
            vehiculo?.let { Text("Vehículo: ${it.descripcion}", style = MaterialTheme.typography.bodyMedium) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (v.accesible) Etiqueta("Accesible")
                if (v.equipaje) Etiqueta("Permite equipaje")
                Etiqueta("Riesgo ${v.ruta.nivelRiesgo.name.lowercase()}")
            }

            Titulo("Elige tus plazas")
            Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("$plazas ${if (plazas == 1) "plaza" else "plazas"}", fontWeight = FontWeight.SemiBold)
                        Text("Quedan ${v.plazasDisponibles} disponibles", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Text((v.aportePorPlaza * plazas).mxn(), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.width(8.dp))
                    Stepper(plazas, 1, maxPlazas) { plazas = it }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Verified, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Viaje cubierto por las normas de seguridad de la comunidad ITZ-Compartido.", style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            when {
                v.conductorId == yo.idUsuario -> Text("Este es tu propio viaje.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                v.estado != EstadoViaje.PROGRAMADO -> Text("Este viaje ya no admite reservas.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                activa != null -> Button(onClick = { acc.abrirReserva(activa.idSolicitud) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text(if (activa.estado == EstadoSolicitud.PENDIENTE) "Ver mi solicitud (pendiente)" else "Ver mi reserva")
                }
                v.plazasDisponibles == 0 -> Text("No quedan plazas disponibles.", color = MaterialTheme.colorScheme.error)
                else -> Button(onClick = {
                    ItzRepository.solicitarLugar(idViaje, yo.idUsuario, plazas)
                        .onSuccess { acc.abrirReserva(it.idSolicitud) }
                        .onFailure { error = it.message }
                }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Reservar por ${(v.aportePorPlaza * plazas).mxn()}") }
            }
        }
    }
}

private class EstadoVisual(val icono: ImageVector, val titulo: String, val detalle: String, val color: Color)

/** Reserva confirmada (o solicitud pendiente / rechazada). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReservaScreen(idSolicitud: Int, acc: Acciones) {
    val solicitudes by ItzRepository.solicitudes.collectAsState()
    val viajes by ItzRepository.viajes.collectAsState()
    val usuarios by ItzRepository.usuarios.collectAsState()
    val vehiculos by ItzRepository.vehiculos.collectAsState()
    var consejos by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val s = solicitudes.firstOrNull { it.idSolicitud == idSolicitud }
    val v = s?.let { sol -> viajes.firstOrNull { it.idViaje == sol.viajeId } }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Mi reserva") }, navigationIcon = {
            IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") }
        })
    }) { pad ->
        if (s == null || v == null) { Box(Modifier.padding(pad)) { Vacio("Reserva no encontrada") }; return@Scaffold }
        val conductor = usuarios.firstOrNull { it.idUsuario == v.conductorId }
        val vehiculo = vehiculos.firstOrNull { it.idVehiculo == v.vehiculoId }
        val visual = when (s.estado) {
            EstadoSolicitud.ACEPTADA -> EstadoVisual(Icons.Filled.CheckCircle, "¡Reserva confirmada!", "${conductor?.primerNombre()} aceptó tu reserva. Te avisaremos antes de la salida.", Color(0xFF2E7D32))
            EstadoSolicitud.PENDIENTE -> EstadoVisual(Icons.Filled.Schedule, "¡Solicitud enviada!", "${conductor?.primerNombre()} ya recibió tu solicitud. Te avisaremos cuando responda.", MaterialTheme.colorScheme.primary)
            EstadoSolicitud.RECHAZADA -> EstadoVisual(Icons.Filled.Close, "Solicitud rechazada", "El conductor no pudo aceptarla. Puedes buscar otra opción.", MaterialTheme.colorScheme.error)
            EstadoSolicitud.CANCELADA -> EstadoVisual(Icons.Filled.Close, "Reserva cancelada", "Esta reserva ya no está activa.", MaterialTheme.colorScheme.error)
        }
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(visual.icono, contentDescription = null, tint = visual.color, modifier = Modifier.size(72.dp))
            Text(visual.titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(visual.detalle, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row {
                        Text(v.fecha.corto().uppercase(), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                        Etiqueta(when (s.estado) {
                            EstadoSolicitud.ACEPTADA -> "CONFIRMADO"
                            EstadoSolicitud.PENDIENTE -> "PENDIENTE"
                            EstadoSolicitud.RECHAZADA -> "RECHAZADO"
                            EstadoSolicitud.CANCELADA -> "CANCELADO"
                        })
                    }
                    Text(v.horaSalida.hhmm(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("● ${v.origen.nombre}")
                    Text("● ${v.destino.nombre}")
                    HorizontalDivider()
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { acc.abrirUsuario(v.conductorId) }) {
                        Avatar(conductor, tam = 40)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(conductor?.nombre ?: "", fontWeight = FontWeight.Bold)
                            Text("${vehiculo?.descripcion ?: ""} · ${vehiculo?.placas ?: ""}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text((v.aportePorPlaza * s.plazas).mxn(), fontWeight = FontWeight.Bold)
                    }
                    Text("${s.plazas} ${if (s.plazas == 1) "plaza" else "plazas"}", style = MaterialTheme.typography.bodySmall)
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { acc.abrirChat(v.idViaje, v.conductorId) }, enabled = s.estado == EstadoSolicitud.ACEPTADA, modifier = Modifier.weight(1f)) { Text("Abrir chat") }
                OutlinedButton(onClick = { acc.abrirUsuario(v.conductorId) }, modifier = Modifier.weight(1f)) { Text("Ver perfil") }
            }
            if (s.estado == EstadoSolicitud.ACEPTADA && v.estado == EstadoViaje.EN_CURSO)
                Button(onClick = { acc.abrirViaje(v.idViaje) }, modifier = Modifier.fillMaxWidth()) { Text("Ver mapa del viaje") }
            if ((s.estado == EstadoSolicitud.PENDIENTE || s.estado == EstadoSolicitud.ACEPTADA) && v.estado == EstadoViaje.PROGRAMADO)
                TextButton(onClick = { ItzRepository.cancelarSolicitud(s.idSolicitud).onFailure { error = it.message } }) { Text("Cancelar reserva", color = MaterialTheme.colorScheme.error) }
            TextButton(onClick = { consejos = !consejos }) { Text("Consejos de seguridad para tu viaje") }
            if (consejos) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("• Verifica el nombre, vehículo y placas antes de abordar.")
                    Text("• Reúnete en un punto visible y con iluminación.")
                    Text("• Comparte tu viaje con alguien de confianza.")
                    Text("• Configura tu contacto de emergencia en tu perfil.")
                    Text("• Usa el botón SOS si te sientes en peligro.")
                }
            }
        }
    }
}
