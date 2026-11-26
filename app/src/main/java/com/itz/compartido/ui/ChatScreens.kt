package com.itz.compartido.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.itz.compartido.Acciones
import com.itz.compartido.data.ItzRepository

/** Lista de chats: una conversación por reserva confirmada. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsScreen(acc: Acciones) {
    val yo = usuarioActual() ?: return
    val mensajes by ItzRepository.mensajes.collectAsState()
    val solicitudes by ItzRepository.solicitudes.collectAsState()
    val viajes by ItzRepository.viajes.collectAsState()
    val lista = remember(mensajes, solicitudes, viajes) { ItzRepository.conversaciones(yo.idUsuario) }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Chats") }, navigationIcon = {
            IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") }
        })
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (lista.isEmpty()) item { Vacio("Aquí aparecerán tus conversaciones cuando una reserva sea confirmada", Icons.Filled.Chat) }
            items(lista, key = { "${it.viajeId}-${it.otroId}" }) { c ->
                val otro = ItzRepository.usuario(c.otroId)
                val v = ItzRepository.viaje(c.viajeId)
                Card(Modifier.fillMaxWidth().clickable { acc.abrirChat(c.viajeId, c.otroId) }) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(otro?.iniciales() ?: "?", 44)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(otro?.nombre ?: "", fontWeight = FontWeight.Bold)
                            Text(
                                v?.let { "${it.fecha.etiqueta()} ${it.horaSalida.hhmm()} · ${it.destino.nombre}" } ?: "",
                                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                c.ultimo?.contenido ?: "Sin mensajes todavía", maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (c.sinLeer > 0) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            c.ultimo?.let { Text(it.hora.fechaHora(), style = MaterialTheme.typography.labelSmall) }
                            if (c.sinLeer > 0) Badge { Text("${c.sinLeer}") }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viajeId: Int, otroId: Int, acc: Acciones) {
    val yo = usuarioActual() ?: return
    val todos by ItzRepository.mensajes.collectAsState()
    val solicitudes by ItzRepository.solicitudes.collectAsState()
    val viajes by ItzRepository.viajes.collectAsState()
    val lista = remember(todos) { ItzRepository.mensajesEntre(viajeId, yo.idUsuario, otroId) }
    val habilitado = remember(solicitudes, viajes) { ItzRepository.puedeChatear(viajeId, yo.idUsuario, otroId) }
    val otro = ItzRepository.usuario(otroId)
    var texto by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val estadoLista = rememberLazyListState()

    LaunchedEffect(lista.size) {
        ItzRepository.marcarLeidos(viajeId, yo.idUsuario, otroId)
        if (lista.isNotEmpty()) estadoLista.animateScrollToItem(lista.lastIndex)
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(otro?.iniciales() ?: "?", 36)
                        Spacer(Modifier.width(10.dp))
                        Text(otro?.nombre ?: "Chat")
                    }
                },
                navigationIcon = { IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") } }
            )
        },
        bottomBar = {
            Column(Modifier.navigationBarsPadding().padding(8.dp)) {
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (!habilitado) {
                    Text("El chat no está disponible para este viaje.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                } else Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = texto, onValueChange = { texto = it }, placeholder = { Text("Escribe un mensaje") },
                        modifier = Modifier.weight(1f), maxLines = 3
                    )
                    IconButton(onClick = {
                        ItzRepository.enviarMensaje(viajeId, yo.idUsuario, otroId, texto)
                            .onSuccess { texto = ""; error = null }
                            .onFailure { error = it.message }
                    }) { Icon(Icons.Filled.Send, contentDescription = "Enviar", tint = MaterialTheme.colorScheme.primary) }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(), state = estadoLista,
            contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (lista.isEmpty()) item { Vacio("Coordina aquí el punto de encuentro con ${otro?.primerNombre() ?: "el otro usuario"}") }
            items(lista, key = { it.idMensaje }) { m ->
                if (m.sistema) {
                    Text(
                        m.contenido, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall, fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val mio = m.deId == yo.idUsuario
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mio) Arrangement.End else Arrangement.Start) {
                        Surface(
                            color = if (mio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.widthIn(max = 280.dp)
                        ) {
                            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Text(m.contenido, color = if (mio) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                                Text(
                                    m.hora.toLocalTime().hhmm(), style = MaterialTheme.typography.labelSmall,
                                    color = (if (mio) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface).copy(alpha = 0.7f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
