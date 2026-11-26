package com.itz.compartido.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.itz.compartido.model.Usuario
import com.itz.compartido.model.Viaje
import java.time.LocalDate
import java.time.LocalTime

/** Buscar trayecto (formulario) y Viajes disponibles (resultados). */
@Composable
fun BuscarTab(yo: Usuario, acc: Acciones) {
    var origen by rememberSaveable { mutableStateOf("") }
    var destino by rememberSaveable { mutableStateOf("ITZ") }
    var fecha by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1)) }
    var hora by rememberSaveable { mutableStateOf<LocalTime?>(null) }
    var plazas by rememberSaveable { mutableIntStateOf(1) }
    var soloVerificados by rememberSaveable { mutableStateOf(true) }
    var accesible by rememberSaveable { mutableStateOf(false) }
    var equipaje by rememberSaveable { mutableStateOf(false) }
    var resultados by rememberSaveable { mutableStateOf(false) }
    var calMin by rememberSaveable { mutableStateOf(0.0) }
    var verFecha by remember { mutableStateOf(false) }
    var verHora by remember { mutableStateOf(false) }

    if (resultados) {
        BackHandler { resultados = false }
        ResultadosViajes(
            yo, acc, origen, destino, fecha, hora, plazas, soloVerificados, accesible, equipaje, calMin,
            onCalMin = { calMin = it }, onVolver = { resultados = false }
        )
        return
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Buscar trayecto", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Campo(origen, { origen = it }, "Salida (opcional)", icono = Icons.Filled.LocationOn)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ItzRepository.ZONAS.keys.forEach { z -> AssistChip(onClick = { origen = z }, label = { Text(z) }) }
        }
        Campo(destino, { destino = it }, "Destino", icono = Icons.Filled.Place)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { destino = "ITZ" }, label = { Text("ITZ") })
            ItzRepository.ZONAS.keys.forEach { z -> AssistChip(onClick = { destino = z }, label = { Text(z) }) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CampoSeleccion("Fecha", fecha.etiqueta(), Icons.Filled.DateRange, { verFecha = true }, Modifier.weight(1f))
            CampoSeleccion("Hora", hora?.hhmm() ?: "Cualquiera", Icons.Filled.Schedule, { verHora = true }, Modifier.weight(1f))
        }
        if (hora != null) TextButton(onClick = { hora = null }) { Text("Quitar hora (mostrar todo el día)") }
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PASAJEROS", style = MaterialTheme.typography.labelSmall)
                    Text("$plazas ${if (plazas == 1) "plaza" else "plazas"}", fontWeight = FontWeight.SemiBold)
                }
                Stepper(plazas, 1, 6) { plazas = it }
            }
        }
        Text("Preferencias", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(soloVerificados, { soloVerificados = !soloVerificados }, label = { Text("Solo verificados") })
            FilterChip(accesible, { accesible = !accesible }, label = { Text("Accesible") })
            FilterChip(equipaje, { equipaje = !equipaje }, label = { Text("Equipaje") })
        }
        Button(onClick = { resultados = true }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Buscar viajes") }
    }
    if (verFecha) FechaDialog(fecha, { fecha = it }, { verFecha = false })
    if (verHora) HoraDialog(hora ?: LocalTime.of(7, 0), { hora = it }, { verHora = false })
}

@Composable
private fun ResultadosViajes(
    yo: Usuario, acc: Acciones, origen: String, destino: String, fecha: LocalDate, hora: LocalTime?, plazas: Int,
    soloVerificados: Boolean, accesible: Boolean, equipaje: Boolean, calMin: Double,
    onCalMin: (Double) -> Unit, onVolver: () -> Unit
) {
    val viajes by ItzRepository.viajes.collectAsState()
    val usuarios by ItzRepository.usuarios.collectAsState()
    var orden by remember { mutableIntStateOf(0) } // 0 = más temprano, 1 = menor aporte
    var filtros by remember { mutableStateOf(false) }

    // Se recalcula cuando cambian los viajes publicados
    val base = remember(viajes, usuarios, origen, destino, fecha, hora, plazas, soloVerificados, accesible, equipaje, calMin) {
        ItzRepository.buscar(origen, destino, fecha, hora, plazas, soloVerificados, accesible, equipaje, calMin, yo.idUsuario)
    }
    val lista = if (orden == 0) base.sortedBy { it.horaSalida } else base.sortedBy { it.aportePorPlaza }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onVolver) { Icon(Icons.Filled.ArrowBack, contentDescription = "Volver") }
            Text("Viajes disponibles", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            IconButton(onClick = { filtros = true }) { Icon(Icons.Filled.Menu, contentDescription = "Filtros") }
        }
        Surface(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
            Column(Modifier.padding(12.dp)) {
                Text("${origen.ifBlank { "Cualquier salida" }} → ${destino.ifBlank { "Cualquier destino" }}", fontWeight = FontWeight.SemiBold)
                Text("${fecha.corto()} · ${if (hora != null) "desde las ${hora.hhmm()}" else "todo el día"} · $plazas ${if (plazas == 1) "plaza" else "plazas"}", style = MaterialTheme.typography.bodySmall)
            }
        }
        Row(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${lista.size} ${if (lista.size == 1) "conductor verificado" else "conductores verificados"}", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = { orden = (orden + 1) % 2 }) { Text(if (orden == 0) "Más temprano" else "Menor aporte") }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (lista.isEmpty()) item { Vacio("No hay viajes con esos criterios. Prueba otra fecha u hora.", Icons.Filled.Search) }
            items(lista, key = { it.idViaje }) { v -> TarjetaResultado(v, usuarios.firstOrNull { it.idUsuario == v.conductorId }, acc) }
        }
    }
    if (filtros) {
        AlertDialog(
            onDismissRequest = { filtros = false },
            title = { Text("Filtros") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Calificación mínima del conductor")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.0 to "Todas", 4.0 to "4.0+", 4.5 to "4.5+").forEach { (v, t) ->
                            FilterChip(calMin == v, { onCalMin(v) }, label = { Text(t) })
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { filtros = false }) { Text("Listo") } }
        )
    }
}

@Composable
private fun TarjetaResultado(v: Viaje, c: Usuario?, acc: Acciones) {
    Card(Modifier.fillMaxWidth().clickable { acc.abrirDetalle(v.idViaje) }) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(c?.iniciales() ?: "?", 40)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(c?.nombre ?: "", fontWeight = FontWeight.Bold)
                    InsigniaVerificado()
                }
                Text(v.aportePorPlaza.mxn(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("● ${v.origen.nombre}", style = MaterialTheme.typography.bodyMedium)
                    Text("● ${v.destino.nombre}", style = MaterialTheme.typography.bodyMedium)
                }
                Text(v.horaSalida.hhmm(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("★ ${c?.calificacionTxt() ?: ""} · ${c?.viajesRealizados ?: 0} viajes", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text("${v.plazasDisponibles} ${if (v.plazasDisponibles == 1) "plaza" else "plazas"}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}
