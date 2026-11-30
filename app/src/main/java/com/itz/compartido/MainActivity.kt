package com.itz.compartido

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.itz.compartido.data.ItzRepository
import com.itz.compartido.model.EstadoVerificacion
import com.itz.compartido.model.Rol
import com.itz.compartido.notify.Notifier
import com.itz.compartido.ui.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ItzRepository.init(this)
        enableEdgeToEdge()
        Notifier.crearCanal(this)
        setContent { ItzTheme { AppRoot() } }
    }
}

/** Acciones de navegación que reciben las pantallas. */
class Acciones(
    val abrirDetalle: (Int) -> Unit,
    val abrirReserva: (Int) -> Unit,
    val abrirViaje: (Int) -> Unit,
    val abrirChats: () -> Unit,
    val abrirChat: (Int, Int) -> Unit,
    val abrirAvisos: () -> Unit,
    val abrirUsuario: (Int) -> Unit,
    val volver: () -> Unit
)

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val yo = usuarioActual()
    val estadoSesion = when {
        yo == null -> 0
        yo.rol == Rol.ADMIN -> 1
        yo.verificacion != EstadoVerificacion.APROBADA -> 2
        else -> 3
    }

    val permiso = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33) permiso.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    // RF-12: notificaciones del sistema para avisos dirigidos al usuario con sesión activa
    LaunchedEffect(Unit) {
        ItzRepository.eventos.collect { n ->
            if (n.usuarioId == ItzRepository.sesionId.value) Notifier.mostrar(ctx, n)
        }
    }

    when (estadoSesion) {
        0 -> AuthScreen()
        1 -> AdminScreen()
        2 -> PendienteScreen()
        else -> {
            val nav = rememberNavController()
            val acciones = remember(nav) {
                Acciones(
                    abrirDetalle = { nav.navigate("detalle/$it") },
                    abrirReserva = { nav.navigate("reserva/$it") },
                    abrirViaje = { nav.navigate("viaje/$it") },
                    abrirChats = { nav.navigate("chats") },
                    abrirChat = { v, o -> nav.navigate("chat/$v/$o") },
                    abrirAvisos = { nav.navigate("avisos") },
                    abrirUsuario = { nav.navigate("usuario/$it") },
                    volver = { nav.popBackStack() }
                )
            }
            val entero = { nombre: String -> listOf(navArgument(nombre) { type = NavType.IntType }) }
            NavHost(nav, startDestination = "home") {
                composable("home") { HomeScreen(acciones) }
                composable("detalle/{id}", arguments = entero("id")) { e ->
                    DetalleViajeScreen(e.arguments?.getInt("id") ?: -1, acciones)
                }
                composable("reserva/{id}", arguments = entero("id")) { e ->
                    ReservaScreen(e.arguments?.getInt("id") ?: -1, acciones)
                }
                composable("viaje/{id}", arguments = entero("id")) { e ->
                    ViajeScreen(e.arguments?.getInt("id") ?: -1, acciones)
                }
                composable("chats") { ChatsScreen(acciones) }
                composable("chat/{viaje}/{otro}", arguments = entero("viaje") + entero("otro")) { e ->
                    ChatScreen(e.arguments?.getInt("viaje") ?: -1, e.arguments?.getInt("otro") ?: -1, acciones)
                }
                composable("avisos") { AvisosScreen(acciones) }
                composable("usuario/{id}", arguments = entero("id")) { e ->
                    UsuarioScreen(e.arguments?.getInt("id") ?: -1, acciones)
                }
            }
        }
    }
}
