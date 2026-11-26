package com.itz.compartido.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.*
import java.util.Locale

/** Administración: verificar cuentas, validar documentos, suspender, atender incidencias y reportes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Administración ITZ") }, actions = {
            IconButton(onClick = { ItzRepository.cerrarSesion() }) { Icon(Icons.Filled.ExitToApp, contentDescription = "Cerrar sesión") }
        })
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            TabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Usuarios") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Incidencias") })
                Tab(tab == 2, { tab = 2 }, text = { Text("Reportes") })
            }
            when (tab) {
                0 -> UsuariosAdmin()
                1 -> IncidenciasAdmin()
                else -> ReportesAdmin()
            }
        }
    }
}

@Composable
private fun UsuariosAdmin() {
    val usuarios by ItzRepository.usuarios.collectAsState()
    val lista = usuarios.filter { it.rol != Rol.ADMIN }.sortedBy { if (it.verificacion == EstadoVerificacion.PENDIENTE) 0 else if (it.rol == Rol.CONDUCTOR && !it.documentosVerificados) 1 else 2 }
    var rechazando by remember { mutableStateOf<Usuario?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(lista, key = { it.idUsuario }) { u ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(u.nombre, fontWeight = FontWeight.Bold)
                    Text("${u.correoInstitucional} · ${u.matricula}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Etiqueta(if (u.rol == Rol.CONDUCTOR) "Conductor" else "Pasajero")
                        Etiqueta(
                            when (u.verificacion) {
                                EstadoVerificacion.PENDIENTE -> "Cuenta pendiente"
                                EstadoVerificacion.APROBADA -> "Cuenta verificada"
                                EstadoVerificacion.RECHAZADA -> "Cuenta rechazada"
                            },
                            if (u.verificacion == EstadoVerificacion.PENDIENTE) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer
                        )
                        if (u.suspendido) Etiqueta("Suspendido", MaterialTheme.colorScheme.errorContainer)
                    }
                    if (u.rol == Rol.CONDUCTOR) {
                        val veh = ItzRepository.vehiculosDe(u.idUsuario).joinToString { "${it.descripcion} ${it.placas}" }
                        Text("Licencia ${u.licencia} · $veh", style = MaterialTheme.typography.bodySmall)
                        Text(if (u.documentosVerificados) "Documentos validados" else "Documentos pendientes")
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (u.verificacion == EstadoVerificacion.PENDIENTE) {
                            Button(onClick = { ItzRepository.aprobarCuenta(u.idUsuario) }) { Text("Aprobar") }
                            OutlinedButton(onClick = { rechazando = u }) { Text("Rechazar") }
                        }
                        if (u.rol == Rol.CONDUCTOR && !u.documentosVerificados)
                            Button(onClick = { ItzRepository.validarDocumentos(u.idUsuario) }) { Text("Validar documentos") }
                        OutlinedButton(onClick = { ItzRepository.suspender(u.idUsuario, !u.suspendido) }) { Text(if (u.suspendido) "Reactivar" else "Suspender") }
                    }
                }
            }
        }
    }
    rechazando?.let { u ->
        var motivo by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { rechazando = null },
            title = { Text("Rechazar a ${u.nombre}") },
            text = { Campo(motivo, { motivo = it }, "Motivo (se le mostrará al usuario)") },
            confirmButton = { TextButton(onClick = { ItzRepository.rechazarCuenta(u.idUsuario, motivo); rechazando = null }) { Text("Rechazar") } },
            dismissButton = { TextButton(onClick = { rechazando = null }) { Text("Cancelar") } }
        )
    }
}

@Composable
private fun IncidenciasAdmin() {
    val incidencias by ItzRepository.incidencias.collectAsState()
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (incidencias.isEmpty()) item { Vacio("Sin incidencias registradas") }
        items(incidencias.sortedByDescending { it.fecha }, key = { it.idIncidencia }) { i ->
            val sos = i.tipo == TipoIncidencia.SOS
            Card(
                colors = CardDefaults.cardColors(containerColor = if (sos && i.estado == EstadoIncidencia.PENDIENTE) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("${i.tipo.etiqueta} · viaje #${i.viajeId}", fontWeight = FontWeight.Bold)
                    Text("Reporta: ${ItzRepository.nombreDe(i.reportaId)}" + (i.relacionadoId?.let { " · Relacionado: ${ItzRepository.nombreDe(it)}" } ?: ""))
                    Text(i.descripcion)
                    if (i.lat != null && i.lon != null) Text("Ubicación: ${String.format(Locale.US, "%.5f, %.5f", i.lat, i.lon)}", style = MaterialTheme.typography.bodySmall)
                    Text(i.fecha.fechaHora(), style = MaterialTheme.typography.labelSmall)
                    if (i.estado == EstadoIncidencia.PENDIENTE) Button(onClick = { ItzRepository.atenderIncidencia(i.idIncidencia) }) { Text("Marcar como atendida") }
                    else Etiqueta("Atendida")
                }
            }
        }
    }
}

@Composable
private fun ReportesAdmin() {
    val u by ItzRepository.usuarios.collectAsState()
    val v by ItzRepository.viajes.collectAsState()
    val s by ItzRepository.solicitudes.collectAsState()
    val c by ItzRepository.calificaciones.collectAsState()
    val inc by ItzRepository.incidencias.collectAsState()
    val r = remember(u, v, s, c, inc) { ItzRepository.reporte() }
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Reporte de uso", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Fila("Usuarios registrados", r.usuarios.toString())
        Fila("Cuentas pendientes de verificar", r.cuentasPendientes.toString())
        Fila("Conductores", r.conductores.toString())
        Fila("Viajes publicados", r.viajesPublicados.toString())
        Fila("Viajes finalizados", r.viajesFinalizados.toString())
        Fila("Solicitudes de lugar", r.solicitudes.toString())
        Fila("Calificación promedio", if (r.calificacionGlobal == 0.0) "—" else String.format(Locale.US, "%.2f", r.calificacionGlobal))
        Fila("Incidencias pendientes", r.incidenciasPendientes.toString())
    }
}

@Composable
private fun Fila(etiqueta: String, valor: String) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(etiqueta)
            Text(valor, fontWeight = FontWeight.Bold)
        }
    }
}
