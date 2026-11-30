package com.itz.compartido.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.itz.compartido.Acciones
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.Rol
import com.itz.compartido.model.Usuario
import java.io.File

@Composable
fun PerfilTab(yo: Usuario, acc: Acciones, mostrar: (String) -> Unit) {
    val ctx = LocalContext.current
    val vehiculos by ItzRepository.vehiculos.collectAsState()
    val mios = vehiculos.filter { it.conductorId == yo.idUsuario }
    var tel by remember(yo.idUsuario) { mutableStateOf(yo.telefono) }
    var carrera by remember(yo.idUsuario) { mutableStateOf(yo.carrera) }
    var semestre by remember(yo.idUsuario) { mutableStateOf(if (yo.semestre > 0) yo.semestre.toString() else "") }
    var cNombre by remember(yo.idUsuario) { mutableStateOf(yo.contactoEmergenciaNombre) }
    var cTel by remember(yo.idUsuario) { mutableStateOf(yo.contactoEmergenciaTel) }
    var agregando by remember { mutableStateOf(false) }

    val launcherFoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            try {
                val inputStream = ctx.contentResolver.openInputStream(it)
                val destFile = File(ctx.filesDir, "foto_perfil_${yo.idUsuario}.jpg")
                destFile.outputStream().use { out -> inputStream?.copyTo(out) }
                ItzRepository.actualizarFoto(yo.idUsuario, destFile.absolutePath)
                mostrar("Foto de perfil actualizada")
            } catch (e: Exception) {
                mostrar("Error al actualizar foto: ${e.message}")
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable { launcherFoto.launch("image/*") }) {
                Avatar(yo.iniciales(), yo.fotoUri, 72)
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).size(26.dp)
                ) {
                    Icon(Icons.Filled.CameraAlt, contentDescription = "Cambiar foto", tint = Color.White, modifier = Modifier.padding(4.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column {
                Text(yo.nombre, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(yo.correoInstitucional, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = { launcherFoto.launch("image/*") }, contentPadding = PaddingValues(0.dp)) {
                    Text("Cambiar foto de perfil", style = MaterialTheme.typography.labelMedium)
                }
                InsigniaVerificado()
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Etiqueta(if (yo.rol == Rol.CONDUCTOR) "Conductor" else "Pasajero")
            Etiqueta("★ ${yo.calificacionTxt()}")
            Etiqueta("${yo.viajesRealizados} viajes")
        }
        Text("Número de control: ${yo.matricula}", style = MaterialTheme.typography.bodySmall)
        HorizontalDivider()
        Titulo("Datos académicos y contacto")
        Campo(carrera, { carrera = it }, "Carrera")
        Campo(semestre, { semestre = it }, "Semestre", KeyboardType.Number)
        Campo(tel, { tel = it }, "Teléfono (10 dígitos)", KeyboardType.Phone, icono = Icons.Filled.Phone)
        HorizontalDivider()
        Titulo("Contacto de emergencia (SOS)")
        Text("Recibirá un mensaje con tu ubicación si activas el botón SOS durante un viaje.", style = MaterialTheme.typography.bodySmall)
        Campo(cNombre, { cNombre = it }, "Nombre del contacto")
        Campo(cTel, { cTel = it }, "Teléfono del contacto (10 dígitos)", KeyboardType.Phone)
        Button(onClick = {
            ItzRepository.actualizarPerfil(yo.idUsuario, tel, carrera, semestre.toIntOrNull(), cNombre, cTel)
                .onSuccess { mostrar("Perfil actualizado") }
                .onFailure { mostrar(it.message ?: "Error") }
        }, modifier = Modifier.fillMaxWidth()) { Text("Guardar cambios") }

        if (yo.rol == Rol.CONDUCTOR) {
            HorizontalDivider()
            Titulo("Mis vehículos")
            Text(if (yo.documentosVerificados) "Documentos validados" else "Documentos pendientes de validación", style = MaterialTheme.typography.bodySmall)
            mios.forEach { v -> Text("• ${v.descripcion} · ${v.placas} · ${v.capacidadAsientos} asientos") }
            OutlinedButton(onClick = { agregando = true }) { Text("Agregar vehículo") }
        }
        HorizontalDivider()
        OutlinedButton(onClick = { ItzRepository.cerrarSesion() }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.ExitToApp, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Cerrar sesión")
        }
    }
    if (agregando) AgregarVehiculoDialog(yo.idUsuario, mostrar) { agregando = false }
}

@Composable
private fun AgregarVehiculoDialog(id: Int, mostrar: (String) -> Unit, onCerrar: () -> Unit) {
    var placas by remember { mutableStateOf("") }
    var modelo by remember { mutableStateOf("") }
    var color by remember { mutableStateOf("") }
    var asientos by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Agregar vehículo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Campo(placas, { placas = it }, "Placas")
                Campo(modelo, { modelo = it }, "Modelo")
                Campo(color, { color = it }, "Color")
                Campo(asientos, { asientos = it }, "Asientos para pasajeros", KeyboardType.Number)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                ItzRepository.agregarVehiculo(id, placas, modelo, color, asientos.toIntOrNull())
                    .onSuccess { mostrar("Vehículo agregado"); onCerrar() }
                    .onFailure { error = it.message }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}
