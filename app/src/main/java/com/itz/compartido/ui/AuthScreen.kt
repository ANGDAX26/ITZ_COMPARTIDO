package com.itz.compartido.ui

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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.EstadoVerificacion

@Composable
fun AuthScreen() {
    var registro by rememberSaveable { mutableStateOf(false) }
    var recuperar by remember { mutableStateOf(false) }
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(8.dp))
            Avatar("ITZ", 72)
            Text("ITZ-COMPARTIDO", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Tu campus, más cerca.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Comparte trayectos con tu comunidad universitaria. Menos coches, más conexiones.",
                textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Verified, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Solo estudiantes y personal con correo institucional verificado.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (registro) RegistroForm(onYaTengoCuenta = { registro = false })
            else LoginForm(onCrearCuenta = { registro = true }, onOlvide = { recuperar = true })
        }
    }
    if (recuperar) RecuperarDialog(onCerrar = { recuperar = false })
}

@Composable
private fun ColumnScope.LoginForm(onCrearCuenta: () -> Unit, onOlvide: () -> Unit) {
    var correo by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    Campo(correo, { correo = it }, "Correo institucional", KeyboardType.Email, icono = Icons.Filled.Email)
    Campo(pass, { pass = it }, "Contraseña", password = true, icono = Icons.Filled.Lock)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(
        onClick = { ItzRepository.login(correo, pass).onFailure { error = it.message } },
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) { Text("Iniciar sesión") }
    TextButton(onClick = onOlvide) { Text("¿Olvidaste tu contraseña?") }
    TextButton(onClick = onCrearCuenta) { Text("Crear una cuenta") }

    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Cuentas de demostración", fontWeight = FontWeight.Bold)
            Text("Pasajera: sofia${ItzRepository.DOMINIO_ITZ} / 123456", style = MaterialTheme.typography.bodySmall)
            Text("Conductor: carlos${ItzRepository.DOMINIO_ITZ} / 123456", style = MaterialTheme.typography.bodySmall)
            Text("Conductora sin validar: mariana${ItzRepository.DOMINIO_ITZ} / 123456", style = MaterialTheme.typography.bodySmall)
            Text("Cuenta por verificar: pedro${ItzRepository.DOMINIO_ITZ} / 123456", style = MaterialTheme.typography.bodySmall)
            Text("Administrador: admin${ItzRepository.DOMINIO_ITZ} / admin123", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ColumnScope.RegistroForm(onYaTengoCuenta: () -> Unit) {
    var nombre by rememberSaveable { mutableStateOf("") }
    var matricula by rememberSaveable { mutableStateOf("") }
    var correo by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var confirmar by rememberSaveable { mutableStateOf("") }
    var acepto by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Text("Crea una cuenta", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    Text("Ingresa tus datos para comprobar que perteneces a la comunidad del ITZ.", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    Campo(nombre, { nombre = it }, "Nombre completo", icono = Icons.Filled.Person)
    Campo(matricula, { matricula = it }, "Número de control o matrícula", KeyboardType.Number)
    Campo(correo, { correo = it }, "correoinstitucional${ItzRepository.DOMINIO_ITZ}", KeyboardType.Email, icono = Icons.Filled.Email)
    Campo(pass, { pass = it }, "Contraseña (mínimo 6 caracteres)", password = true, icono = Icons.Filled.Lock)
    Campo(confirmar, { confirmar = it }, "Confirmar contraseña", password = true, icono = Icons.Filled.Lock)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(acepto, { acepto = it })
        Text(
            "Acepto los términos y condiciones y la política de privacidad. ITZ-Compartido solo conecta " +
                "usuarios para compartir gastos de traslado; no presta servicio de transporte.",
            style = MaterialTheme.typography.bodySmall
        )
    }
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    Button(
        onClick = {
            if (!acepto) { error = "Debes aceptar los términos y condiciones"; return@Button }
            ItzRepository.registrar(nombre, matricula, correo, pass, confirmar).onFailure { error = it.message }
        },
        modifier = Modifier.fillMaxWidth().height(50.dp)
    ) { Text("Registrarme") }
    TextButton(onClick = onYaTengoCuenta) { Text("Ya tengo cuenta · Iniciar sesión") }
}

@Composable
private fun RecuperarDialog(onCerrar: () -> Unit) {
    var correo by remember { mutableStateOf("") }
    var codigoGenerado by remember { mutableStateOf<String?>(null) }
    var codigo by remember { mutableStateOf("") }
    var nueva by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var listo by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Recuperar contraseña") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when {
                    listo -> Text("Contraseña actualizada. Ya puedes iniciar sesión.")
                    codigoGenerado == null -> {
                        Text("Escribe tu correo institucional para enviarte un código.")
                        Campo(correo, { correo = it }, "Correo institucional", KeyboardType.Email)
                    }
                    else -> {
                        Text("Código de demostración: $codigoGenerado\n(En producción se envía a tu correo.)", style = MaterialTheme.typography.bodySmall)
                        Campo(codigo, { codigo = it }, "Código", KeyboardType.Number)
                        Campo(nueva, { nueva = it }, "Nueva contraseña", password = true)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            if (listo) TextButton(onClick = onCerrar) { Text("Cerrar") }
            else TextButton(onClick = {
                if (codigoGenerado == null) {
                    ItzRepository.solicitarCodigo(correo).onSuccess { codigoGenerado = it; error = null }.onFailure { error = it.message }
                } else {
                    ItzRepository.restablecerPassword(correo, codigo, nueva).onSuccess { listo = true; error = null }.onFailure { error = it.message }
                }
            }) { Text(if (codigoGenerado == null) "Enviar código" else "Cambiar contraseña") }
        },
        dismissButton = { if (!listo) TextButton(onClick = onCerrar) { Text("Cancelar") } }
    )
}

/** Verificación institucional (2.1): pendiente, rechazada con corrección o aprobada. */
@Composable
fun PendienteScreen() {
    val yo = usuarioActual() ?: return
    var nombre by remember(yo.idUsuario, yo.nombre) { mutableStateOf(yo.nombre) }
    var matricula by remember(yo.idUsuario, yo.matricula) { mutableStateOf(yo.matricula) }
    var error by remember { mutableStateOf<String?>(null) }
    val rechazada = yo.verificacion == EstadoVerificacion.RECHAZADA
    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Avatar(yo.iniciales(), 64)
            Text(if (rechazada) "Verificación rechazada" else "Verificando tu cuenta", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            if (!rechazada) {
                Text("Estamos confirmando que perteneces a la comunidad del Tecnológico. Cuando termine la verificación podrás buscar y publicar viajes.")
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("${yo.nombre}\n${yo.correoInstitucional}\nControl: ${yo.matricula}")
                    }
                }
                if (ItzRepository.MODO_DEMO) {
                    Button(onClick = { ItzRepository.verificarDemo(yo.idUsuario) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Verificar ahora (solo demostración)")
                    }
                    Text("En producción la aprobación la realiza la administración del ITZ.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                Text("Motivo: ${yo.motivoRechazo}", color = MaterialTheme.colorScheme.error)
                Text("Corrige tus datos y vuelve a enviarlos.")
                Campo(nombre, { nombre = it }, "Nombre completo")
                Campo(matricula, { matricula = it }, "Número de control o matrícula", KeyboardType.Number)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Button(onClick = {
                    ItzRepository.reenviarVerificacion(yo.idUsuario, nombre, matricula).onFailure { error = it.message }
                }, modifier = Modifier.fillMaxWidth()) { Text("Volver a enviar") }
            }
            OutlinedButton(onClick = { ItzRepository.cerrarSesion() }, modifier = Modifier.fillMaxWidth()) { Text("Cerrar sesión") }
        }
    }
}
