package com.itz.compartido.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.itz.compartido.Acciones
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.Rol

/** Notificaciones: nuevas solicitudes, reservas confirmadas, cancelaciones y cambios en los recorridos. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AvisosScreen(acc: Acciones) {
    val yo = usuarioActual() ?: return
    val avisos by ItzRepository.avisos.collectAsState()
    val mios = avisos.filter { it.usuarioId == yo.idUsuario }
    // Se recuerdan los no leídos al abrir para resaltarlos aunque se marquen como leídos enseguida
    val noLeidos = remember { mios.filter { !it.leida }.map { it.id }.toSet() }
    LaunchedEffect(Unit) { ItzRepository.marcarAvisosLeidos(yo.idUsuario) }

    Scaffold(topBar = {
        TopAppBar(title = { Text("Notificaciones") }, navigationIcon = {
            IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") }
        })
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (mios.isEmpty()) item { Vacio("Sin notificaciones por ahora", Icons.Filled.Notifications) }
            items(mios, key = { it.id }) { n ->
                Card(
                    Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (n.id in noLeidos) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Text(n.titulo, fontWeight = FontWeight.Bold)
                        Text(n.mensaje)
                        Text(n.hora.fechaHora(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Perfil público de otro usuario (botón "Ver perfil"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsuarioScreen(id: Int, acc: Acciones) {
    val usuarios by ItzRepository.usuarios.collectAsState()
    val vehiculos by ItzRepository.vehiculos.collectAsState()
    val u = usuarios.firstOrNull { it.idUsuario == id }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Perfil") }, navigationIcon = {
            IconButton(onClick = acc.volver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") }
        })
    }) { pad ->
        if (u == null) { Box(Modifier.padding(pad)) { Vacio("Usuario no encontrado") }; return@Scaffold }
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Avatar(u.iniciales(), 88)
            Text(u.nombre, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (u.verificado) InsigniaVerificado()
            Text(listOfNotNull(u.carrera.takeIf { it.isNotBlank() }, u.semestre.takeIf { it > 0 }?.let { "${it}.º semestre" }).joinToString(" · "))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Etiqueta("★ ${u.calificacionTxt()}")
                Etiqueta("${u.viajesRealizados} viajes")
                Etiqueta(if (u.rol == Rol.CONDUCTOR) "Conductor" else "Pasajero")
            }
            if (u.rol == Rol.CONDUCTOR && u.documentosVerificados) {
                HorizontalDivider()
                Titulo("Vehículos")
                vehiculos.filter { it.conductorId == u.idUsuario }.forEach { Text("${it.descripcion} · ${it.capacidadAsientos} asientos") }
            }
        }
    }
}
