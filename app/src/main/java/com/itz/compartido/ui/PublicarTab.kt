package com.itz.compartido.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.Rol
import com.itz.compartido.model.Usuario
import java.time.LocalDate
import java.time.LocalTime

@Composable
fun PublicarTab(yo: Usuario, mostrar: (String) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        when {
            yo.rol != Rol.CONDUCTOR -> RegistroConductor(yo, mostrar)
            !yo.documentosVerificados -> {
                Text("Publicar un viaje", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Documentos en revisión", fontWeight = FontWeight.Bold)
                        Text("La administración del ITZ debe validar tu licencia y vehículo antes de que puedas publicar viajes. Te avisaremos cuando estén validados.")
                    }
                }
            }
            else -> PublicarViaje(yo, mostrar)
        }
    }
}

@Composable
private fun RegistroConductor(yo: Usuario, mostrar: (String) -> Unit) {
    var licencia by rememberSaveable { mutableStateOf("") }
    var placas by rememberSaveable { mutableStateOf("") }
    var modelo by rememberSaveable { mutableStateOf("") }
    var color by rememberSaveable { mutableStateOf("") }
    var asientos by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Text("Quiero ser conductor", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text("Para publicar viajes necesitas registrar tu licencia y tu vehículo. Un administrador validará tus documentos.")
    Campo(licencia, { licencia = it }, "Número de licencia", icono = Icons.Filled.Badge)
    Campo(placas, { placas = it }, "Placas", icono = Icons.Filled.DirectionsCar)
    Campo(modelo, { modelo = it }, "Modelo del vehículo")
    Campo(color, { color = it }, "Color")
    Campo(asientos, { asientos = it }, "Asientos para pasajeros (1 a 6)", KeyboardType.Number)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(onClick = {
        ItzRepository.registrarConductor(yo.idUsuario, licencia, placas, modelo, color, asientos.toIntOrNull())
            .onSuccess { mostrar("Solicitud enviada. Documentos en revisión") }
            .onFailure { error = it.message }
    }, modifier = Modifier.fillMaxWidth()) { Text("Enviar para validación") }
}

@Composable
private fun PublicarViaje(yo: Usuario, mostrar: (String) -> Unit) {
    val vehiculos by ItzRepository.vehiculos.collectAsState()
    val mios = vehiculos.filter { it.conductorId == yo.idUsuario }

    var paso by rememberSaveable { mutableIntStateOf(1) }
    var haciaItz by rememberSaveable { mutableStateOf(true) }
    var zona by rememberSaveable { mutableStateOf(ItzRepository.ZONAS.keys.first()) }
    var punto by rememberSaveable { mutableStateOf("") }
    var fecha by rememberSaveable { mutableStateOf(LocalDate.now().plusDays(1)) }
    var hora by rememberSaveable { mutableStateOf(LocalTime.of(7, 0)) }
    var plazas by rememberSaveable { mutableIntStateOf(1) }
    var casetas by rememberSaveable { mutableStateOf("") }
    var aporte by rememberSaveable { mutableStateOf("") }
    var vehiculoId by rememberSaveable { mutableIntStateOf(mios.firstOrNull()?.idVehiculo ?: -1) }
    var accesible by rememberSaveable { mutableStateOf(false) }
    var equipaje by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var verFecha by remember { mutableStateOf(false) }
    var verHora by remember { mutableStateOf(false) }

    val vehiculo = mios.firstOrNull { it.idVehiculo == vehiculoId } ?: mios.firstOrNull()
    val sugerido = ItzRepository.aporteSugerido(zona, plazas, casetas.toDoubleOrNull() ?: 0.0)

    Text("Publicar un viaje", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Text(if (paso == 1) "Ruta y horario · Paso 1 de 2" else "Confirmación · Paso 2 de 2", style = MaterialTheme.typography.labelMedium)
    LinearProgressIndicator(progress = { if (paso == 1) 0.5f else 1f }, modifier = Modifier.fillMaxWidth())

    if (paso == 1) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(haciaItz, { haciaItz = true }, label = { Text("Hacia el ITZ") })
            FilterChip(!haciaItz, { haciaItz = false }, label = { Text("Desde el ITZ") })
        }
        Text(if (haciaItz) "Zona de salida" else "Zona de llegada", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ItzRepository.ZONAS.keys.forEach { FilterChip(zona == it, { zona = it }, label = { Text(it) }) }
        }
        Campo(punto, { punto = it }, if (haciaItz) "Punto de salida (opcional)" else "Punto de llegada (opcional)", icono = Icons.Filled.LocationOn)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CampoSeleccion("Fecha", fecha.etiqueta(), Icons.Filled.DateRange, { verFecha = true }, Modifier.weight(1f))
            CampoSeleccion("Hora", hora.hhmm(), Icons.Filled.Schedule, { verHora = true }, Modifier.weight(1f))
        }
        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PLAZAS", style = MaterialTheme.typography.labelSmall)
                    Text("$plazas", fontWeight = FontWeight.SemiBold)
                }
                Stepper(plazas, 1, vehiculo?.capacidadAsientos ?: 6) { plazas = it }
            }
        }
        Text("Vehículo", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            mios.forEach { v ->
                FilterChip(vehiculo?.idVehiculo == v.idVehiculo, { vehiculoId = v.idVehiculo; if (plazas > v.capacidadAsientos) plazas = v.capacidadAsientos },
                    label = { Text("${v.modelo} · ${v.placas}") })
            }
        }
        Campo(casetas, { casetas = it }, "Gasto de casetas (opcional, MXN)", KeyboardType.Decimal)
        Campo(aporte, { aporte = it }, "Aporte por plaza (MXN)", KeyboardType.Decimal, icono = Icons.Filled.AttachMoney)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Sugerido: ${sugerido.mxn()} por plaza", fontWeight = FontWeight.Bold)
                Text("Estimación de gasolina y casetas entre tú y tus pasajeros. El aporte recomendado solo comparte los gastos del trayecto.", style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { aporte = String.format(java.util.Locale.US, "%.0f", sugerido) }) { Text("Usar sugerido") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            val a = aporte.toDoubleOrNull()
            error = when {
                vehiculo == null -> "Registra un vehículo en tu perfil"
                a == null || a <= 0.0 -> "Escribe el aporte por plaza"
                else -> null
            }
            if (error == null) paso = 2
        }, modifier = Modifier.fillMaxWidth().height(50.dp)) { Text("Continuar") }
    } else {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Titulo("Resumen del viaje")
                Text("${fecha.largo()} · ${hora.hhmm()}")
                Text(if (haciaItz) "${punto.ifBlank { zona }} → ITZ (Zacatepec)" else "ITZ (Zacatepec) → ${punto.ifBlank { zona }}")
                Text("$plazas ${if (plazas == 1) "plaza" else "plazas"} · ${(aporte.toDoubleOrNull() ?: 0.0).mxn()} por plaza")
                vehiculo?.let { Text("Vehículo: ${it.descripcion} · ${it.placas}") }
            }
        }
        Text("Opciones", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(accesible, { accesible = !accesible }, label = { Text("Accesible") })
            FilterChip(equipaje, { equipaje = !equipaje }, label = { Text("Permite equipaje") })
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { paso = 1 }, modifier = Modifier.weight(1f)) { Text("Atrás") }
            Button(onClick = {
                ItzRepository.publicarViaje(
                    yo.idUsuario, vehiculo?.idVehiculo ?: -1, zona, haciaItz, punto, fecha, hora, plazas,
                    aporte.toDoubleOrNull(), accesible, equipaje
                ).onSuccess {
                    mostrar("Viaje publicado. Aparecerá en las búsquedas")
                    paso = 1; punto = ""; aporte = ""; casetas = ""; error = null
                }.onFailure { error = it.message }
            }, modifier = Modifier.weight(1f)) { Text("Publicar viaje") }
        }
    }
    if (verFecha) FechaDialog(fecha, { fecha = it }, { verFecha = false })
    if (verHora) HoraDialog(hora, { hora = it }, { verHora = false })
}
