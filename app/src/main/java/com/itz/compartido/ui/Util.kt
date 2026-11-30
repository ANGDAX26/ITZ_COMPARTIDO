package com.itz.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.Usuario
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ES = Locale.forLanguageTag("es-MX")

@Composable
fun usuarioActual(): Usuario? {
    val usuarios by ItzRepository.usuarios.collectAsState()
    val id by ItzRepository.sesionId.collectAsState()
    return usuarios.firstOrNull { it.idUsuario == id }
}

// ---------- Formatos ----------
fun LocalTime.hhmm(): String = format(DateTimeFormatter.ofPattern("HH:mm"))
fun LocalDate.corto(): String = format(DateTimeFormatter.ofPattern("EEE d MMM", ES)).replaceFirstChar { it.uppercase() }
fun LocalDate.largo(): String = format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).replaceFirstChar { it.uppercase() }
fun LocalDate.etiqueta(): String {
    val hoy = LocalDate.now()
    return when (this) {
        hoy -> "Hoy"
        hoy.plusDays(1) -> "Mañana"
        else -> corto()
    }
}
fun LocalDateTime.fechaHora(): String = format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))
fun Double.mxn(): String = "$" + String.format(Locale.US, "%.2f", this)
fun Usuario.iniciales(): String =
    nombre.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
fun Usuario.calificacionTxt(): String =
    if (numCalificaciones == 0) "Nuevo" else String.format(Locale.US, "%.1f", calificacionProm)
fun Usuario.primerNombre(): String = nombre.trim().substringBefore(" ")
fun saludo(): String {
    val h = LocalTime.now().hour
    return if (h < 12) "Buenos días" else if (h < 19) "Buenas tardes" else "Buenas noches"
}

// ---------- Componentes ----------
@Composable
fun Campo(
    valor: String,
    onChange: (String) -> Unit,
    etiqueta: String,
    teclado: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    icono: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onChange,
        label = { Text(etiqueta) },
        singleLine = true,
        leadingIcon = icono?.let { { Icon(it, contentDescription = null) } },
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else teclado),
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        modifier = modifier.fillMaxWidth()
    )
}

/** Campo de solo lectura que abre un selector (fecha, hora...). */
@Composable
fun CampoSeleccion(etiqueta: String, valor: String, icono: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.clickable { onClick() },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(etiqueta.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(valor, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun Avatar(iniciales: String, fotoUri: String? = null, tam: Int = 44) {
    val ctx = LocalContext.current
    val bitmap = remember(fotoUri) {
        if (!fotoUri.isNullOrBlank()) {
            try {
                val uri = android.net.Uri.parse(fotoUri)
                if (uri.scheme == "content" || uri.scheme == "file") {
                    ctx.contentResolver.openInputStream(uri)?.use { stream ->
                        android.graphics.BitmapFactory.decodeStream(stream)
                    }
                } else {
                    android.graphics.BitmapFactory.decodeFile(fotoUri)
                }
            } catch (_: Exception) {
                null
            }
        } else null
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Foto de perfil",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(tam.dp).clip(CircleShape)
        )
    } else {
        Box(
            Modifier.size(tam.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(iniciales, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (tam * 0.36f).sp)
        }
    }
}

@Composable
fun Avatar(usuario: Usuario?, tam: Int = 44) {
    Avatar(iniciales = usuario?.iniciales() ?: "?", fotoUri = usuario?.fotoUri, tam = tam)
}

@Composable
fun Titulo(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
fun Etiqueta(texto: String, color: Color = MaterialTheme.colorScheme.primaryContainer) {
    Surface(color = color, shape = MaterialTheme.shapes.small) {
        Text(texto, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun InsigniaVerificado() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Verified, contentDescription = null, tint = Color(0xFF2E7D32), modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Identidad verificada", style = MaterialTheme.typography.labelSmall, color = Color(0xFF2E7D32))
    }
}

@Composable
fun Vacio(texto: String, icono: ImageVector? = null) {
    Column(Modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (icono != null) {
            Icon(icono, contentDescription = null, modifier = Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f))
            Spacer(Modifier.height(8.dp))
        }
        Text(texto, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Stepper(valor: Int, min: Int, max: Int, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(onClick = { if (valor > min) onChange(valor - 1) }, enabled = valor > min) {
            Icon(Icons.Filled.Remove, contentDescription = "Menos")
        }
        Text("$valor", modifier = Modifier.widthIn(min = 36.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        FilledTonalIconButton(onClick = { if (valor < max) onChange(valor + 1) }, enabled = valor < max) {
            Icon(Icons.Filled.Add, contentDescription = "Más")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FechaDialog(inicial: LocalDate, onElegir: (LocalDate) -> Unit, onCerrar: () -> Unit) {
    val estado = rememberDatePickerState(initialSelectedDateMillis = inicial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        onDismissRequest = onCerrar,
        confirmButton = {
            TextButton(onClick = {
                estado.selectedDateMillis?.let { onElegir(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                onCerrar()
            }) { Text("Aceptar") }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } }
    ) { DatePicker(state = estado) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoraDialog(inicial: LocalTime, onElegir: (LocalTime) -> Unit, onCerrar: () -> Unit) {
    val estado = rememberTimePickerState(initialHour = inicial.hour, initialMinute = inicial.minute, is24Hour = true)
    AlertDialog(
        onDismissRequest = onCerrar,
        confirmButton = { TextButton(onClick = { onElegir(LocalTime.of(estado.hour, estado.minute)); onCerrar() }) { Text("Aceptar") } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar") } },
        text = { TimePicker(state = estado) }
    )
}
