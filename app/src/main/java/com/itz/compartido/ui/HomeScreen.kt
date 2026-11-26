package com.itz.compartido.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.itz.compartido.Acciones
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.*
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun HomeScreen(acc: Acciones) {
    val yo = usuarioActual() ?: return
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val mostrar: (String) -> Unit = { m -> scope.launch { snack.showSnackbar(m) } }
    val items = listOf(
        "Inicio" to Icons.Filled.Home,
        "Buscar" to Icons.Filled.Search,
        "Publicar" to Icons.Filled.AddCircle,
        "Perfil" to Icons.Filled.Person
    )
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        bottomBar = {
            NavigationBar {
                items.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> InicioTab(yo, acc, mostrar, irBuscar = { tab = 1 }, irPublicar = { tab = 2 })
                1 -> BuscarTab(yo, acc)
                2 -> PublicarTab(yo, mostrar)
                else -> PerfilTab(yo, acc, mostrar)
            }
        }
    }
}

private class ItemViaje(val viaje: Viaje, val solicitud: Solicitud?)

@Composable
private fun InicioTab(yo: Usuario, acc: Acciones, mostrar: (String) -> Unit, irBuscar: () -> Unit, irPublicar: () -> Unit) {
    val viajes by ItzRepository.viajes.collectAsState()
    val solicitudes by ItzRepository.solicitudes.collectAsState()
    val usuarios by ItzRepository.usuarios.collectAsState()
    val avisos by ItzRepository.avisos.collectAsState()
    val mensajes by ItzRepository.mensajes.collectAsState()
    var filtro by rememberSaveable { mutableIntStateOf(0) }

    val sinLeerAvisos = avisos.count { it.usuarioId == yo.idUsuario && !it.leida }
    val sinLeerChats = mensajes.count { it.aId == yo.idUsuario && !it.leido }

    // Participaciones como pasajero y como conductor
    val comoPasajero = solicitudes.filter { it.pasajeroId == yo.idUsuario }.mapNotNull { s ->
        viajes.firstOrNull { it.idViaje == s.viajeId }?.let { ItemViaje(it, s) }
    }
    val comoConductor = viajes.filter { it.conductorId == yo.idUsuario }.map { ItemViaje(it, null) }
    val todos = (comoPasajero + comoConductor).sortedByDescending { it.viaje.salida }
    val activo = todos.firstOrNull {
        it.viaje.estado == EstadoViaje.EN_CURSO && (it.solicitud == null || it.solicitud.estado == EstadoSolicitud.ACEPTADA)
    }

    fun proximo(i: ItemViaje) = (i.viaje.estado == EstadoViaje.PROGRAMADO || i.viaje.estado == EstadoViaje.EN_CURSO) &&
        (i.solicitud == null || i.solicitud.estado == EstadoSolicitud.PENDIENTE || i.solicitud.estado == EstadoSolicitud.ACEPTADA)
    fun anterior(i: ItemViaje) = i.viaje.estado == EstadoViaje.FINALIZADO &&
        (i.solicitud == null || (i.solicitud.estado == EstadoSolicitud.ACEPTADA && i.solicitud.abordo))
    fun cancelado(i: ItemViaje) = i.viaje.estado == EstadoViaje.CANCELADO ||
        (i.solicitud != null && (i.solicitud.estado == EstadoSolicitud.CANCELADA || i.solicitud.estado == EstadoSolicitud.RECHAZADA))

    val lista = when (filtro) {
        0 -> todos.filter { proximo(it) }.sortedBy { it.viaje.salida }
        1 -> todos.filter { anterior(it) }
        else -> todos.filter { cancelado(it) && !proximo(it) && !anterior(it) }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(LocalDate.now().largo(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${saludo()}, ${yo.primerNombre()}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = acc.abrirChats) {
                    BadgedBox(badge = { if (sinLeerChats > 0) Badge { Text("$sinLeerChats") } }) {
                        Icon(Icons.Filled.Chat, contentDescription = "Chats")
                    }
                }
                IconButton(onClick = acc.abrirAvisos) {
                    BadgedBox(badge = { if (sinLeerAvisos > 0) Badge { Text("$sinLeerAvisos") } }) {
                        Icon(Icons.Filled.Notifications, contentDescription = "Notificaciones")
                    }
                }
                Spacer(Modifier.width(4.dp))
                Avatar(yo.iniciales(), 40)
            }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { irBuscar() },
                shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(Modifier.width(10.dp))
                    Text("¿A dónde vas?", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = irBuscar, modifier = Modifier.weight(1f)) { Text("Buscar viaje") }
                OutlinedButton(onClick = irPublicar, modifier = Modifier.weight(1f)) { Text("Publicar viaje") }
                OutlinedButton(
                    onClick = { if (activo != null) acc.abrirViaje(activo.viaje.idViaje) else mostrar("No tienes un viaje en curso") },
                    modifier = Modifier.weight(0.8f)
                ) { Icon(Icons.Filled.Map, contentDescription = "Mapa") }
            }
        }
        if (activo != null) item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Viaje en curso", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                        Text("${activo.viaje.origen.nombre} → ${activo.viaje.destino.nombre}", color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Button(
                        onClick = { acc.abrirViaje(activo.viaje.idViaje) },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary, contentColor = MaterialTheme.colorScheme.onSecondary)
                    ) { Text("Abrir mapa") }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tus viajes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Próximos", "Anteriores", "Cancelados").forEachIndexed { i, t ->
                    FilterChip(filtro == i, { filtro = i }, label = { Text(t) })
                }
            }
        }
        if (lista.isEmpty()) item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Vacio(
                    when (filtro) {
                        0 -> "No tienes reservaciones próximas"
                        1 -> "Aún no tienes viajes anteriores"
                        else -> "No tienes viajes cancelados"
                    },
                    Icons.Filled.Search
                )
                if (filtro == 0) Button(onClick = irBuscar) { Text("Buscar tu próximo viaje") }
            }
        }
        items(lista, key = { "${it.viaje.idViaje}-${it.solicitud?.idSolicitud ?: 0}" }) { item ->
            if (item.solicitud != null) TarjetaPasajero(item.viaje, item.solicitud, usuarios.firstOrNull { it.idUsuario == item.viaje.conductorId }, acc, mostrar)
            else TarjetaConductor(item.viaje, solicitudes.filter { it.viajeId == item.viaje.idViaje }, acc, mostrar)
        }
    }
}

@Composable
private fun TarjetaPasajero(v: Viaje, s: Solicitud, conductor: Usuario?, acc: Acciones, mostrar: (String) -> Unit) {
    Card(Modifier.fillMaxWidth().clickable { acc.abrirReserva(s.idSolicitud) }) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${v.fecha.etiqueta()} · ${v.horaSalida.hhmm()}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Etiqueta("Pasajero")
            }
            Text("${v.origen.nombre} → ${v.destino.nombre}")
            Text("Conductor: ${conductor?.nombre ?: ""} · ${s.plazas} ${if (s.plazas == 1) "plaza" else "plazas"} · ${(v.aportePorPlaza * s.plazas).mxn()}", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Etiqueta(
                    when (s.estado) {
                        EstadoSolicitud.PENDIENTE -> "Esperando respuesta"
                        EstadoSolicitud.ACEPTADA -> "Confirmada"
                        EstadoSolicitud.RECHAZADA -> "Rechazada"
                        EstadoSolicitud.CANCELADA -> "Cancelada"
                    }
                )
                if (v.estado == EstadoViaje.EN_CURSO) Etiqueta("En curso", MaterialTheme.colorScheme.secondaryContainer)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (s.estado == EstadoSolicitud.ACEPTADA && v.estado == EstadoViaje.EN_CURSO)
                    Button(onClick = { acc.abrirViaje(v.idViaje) }) { Text("Ver mapa") }
                if (s.estado == EstadoSolicitud.ACEPTADA && v.estado == EstadoViaje.FINALIZADO)
                    Button(onClick = { acc.abrirViaje(v.idViaje) }) { Text("Resumen y calificar") }
                if ((s.estado == EstadoSolicitud.PENDIENTE || s.estado == EstadoSolicitud.ACEPTADA) && v.estado == EstadoViaje.PROGRAMADO)
                    OutlinedButton(onClick = { ItzRepository.cancelarSolicitud(s.idSolicitud).onFailure { mostrar(it.message ?: "Error") } }) { Text("Cancelar") }
            }
        }
    }
}

@Composable
private fun TarjetaConductor(v: Viaje, solicitudes: List<Solicitud>, acc: Acciones, mostrar: (String) -> Unit) {
    val pendientes = solicitudes.filter { it.estado == EstadoSolicitud.PENDIENTE }
    val aceptadas = solicitudes.filter { it.estado == EstadoSolicitud.ACEPTADA }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${v.fecha.etiqueta()} · ${v.horaSalida.hhmm()}", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Etiqueta("Conductor", MaterialTheme.colorScheme.secondaryContainer)
            }
            Text("${v.origen.nombre} → ${v.destino.nombre}")
            Text("${v.plazasDisponibles} de ${v.plazasOfrecidas} plazas libres · ${v.aportePorPlaza.mxn()} por plaza", style = MaterialTheme.typography.bodySmall)
            if (v.estado == EstadoViaje.CANCELADO) Etiqueta("Cancelado")
            if (aceptadas.isNotEmpty())
                Text("Pasajeros: " + aceptadas.joinToString { "${ItzRepository.nombreDe(it.pasajeroId)} (${it.plazas})" }, style = MaterialTheme.typography.bodySmall)
            pendientes.forEach { s ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${ItzRepository.nombreDe(s.pasajeroId)} pide ${s.plazas} ${if (s.plazas == 1) "lugar" else "lugares"}", Modifier.weight(1f))
                    IconButton(onClick = { ItzRepository.responderSolicitud(s.idSolicitud, true).onFailure { mostrar(it.message ?: "Error") } }) {
                        Icon(Icons.Filled.Check, contentDescription = "Aceptar", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { ItzRepository.responderSolicitud(s.idSolicitud, false) }) {
                        Icon(Icons.Filled.Close, contentDescription = "Rechazar", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (v.estado) {
                    EstadoViaje.PROGRAMADO -> {
                        Button(onClick = {
                            ItzRepository.iniciarViaje(v.idViaje).onSuccess { acc.abrirViaje(v.idViaje) }.onFailure { mostrar(it.message ?: "Error") }
                        }) { Text("Iniciar viaje") }
                        OutlinedButton(onClick = { ItzRepository.cancelarViaje(v.idViaje).onFailure { mostrar(it.message ?: "Error") } }) { Text("Cancelar viaje") }
                    }
                    EstadoViaje.EN_CURSO -> Button(onClick = { acc.abrirViaje(v.idViaje) }) { Text("Ver mapa") }
                    EstadoViaje.FINALIZADO -> Button(onClick = { acc.abrirViaje(v.idViaje) }) { Text("Resumen y calificar") }
                    EstadoViaje.CANCELADO -> {}
                }
            }
        }
    }
}
