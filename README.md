# ITZ-Compartido (app Android, MVP v2)

App de viajes compartidos para la comunidad del Instituto Tecnológico de Zacatepec, actualizada con el documento
*ITZ-Compartido — Tema 2* (procesos, arquitectura, datos e interfaces). Kotlin + Jetpack Compose (Material 3),
minSdk 26, targetSdk 35.

## Cómo abrirla
1. Android Studio Ladybug (2024.2) o más reciente, con JDK 17.
2. File > Open > carpeta `ITZ-Compartido`; espera el Gradle Sync.
3. Run en emulador o teléfono con Android 8.0+. APK: Build > Build Bundle(s) / APK(s) > Build APK(s).

> Estado de verificación: la lógica de negocio (`model/` y `data/`) se compiló con Kotlin 2.0.20 y pasó 55 pruebas
> automáticas. La interfaz Compose **no pudo compilarse en el entorno de desarrollo** (no hay Android SDK); si el
> Gradle Sync o la compilación marcan algún error, compártelo para corregirlo.

## Cuentas de demostración (contraseña `123456`, admin `admin123`)
| Cuenta | Correo | Para probar |
|---|---|---|
| Pasajera | sofia@zacatepec.tecnm.mx | buscar, reservar, chat, calificar |
| Conductor validado | carlos@zacatepec.tecnm.mx | aceptar, abordaje, recorrido, finalizar |
| Conductora sin validar | mariana@zacatepec.tecnm.mx | "documentos en revisión" |
| Cuenta por verificar | pedro@zacatepec.tecnm.mx | pantalla de verificación |
| Administrador | admin@zacatepec.tecnm.mx / `admin123` | verificar cuentas, incidencias, reportes |

Flujo sugerido: Sofía busca "Jojutla → ITZ" para mañana y reserva (2 plazas) → cierra sesión → Carlos acepta, abre el
chat, inicia el viaje, marca el abordaje, inicia el recorrido, pulsa SOS (opcional) y finaliza → ambos califican →
`admin` revisa la incidencia y los reportes.

## Pantallas (según el PDF, sección 2.4)
| Interfaz del documento | Implementación |
|---|---|
| Inicio de sesión (+ ¿Olvidaste tu contraseña?, Crear una cuenta) | `AuthScreen` |
| Registro (nombre, control, correo, contraseña y confirmación, términos) | `AuthScreen` (formulario) |
| Verificación institucional (2.1: aprobación, rechazo y corrección) | `PendienteScreen`, `AdminScreen` |
| Menú principal (saludo, búsqueda, Buscar/Publicar, Mis viajes Próximos/Anteriores/Cancelados, Mapa, Notificaciones, Perfil) | `HomeScreen` |
| Búsqueda de viajes (salida, destino, fecha, hora, plazas, preferencias) | `BuscarTab` |
| Viajes disponibles (conductores verificados, ordenar, filtros) | `BuscarTab` (resultados) |
| Detalle del viaje (duración, mapa, plazas, "Reservar por $X", compartir) | `DetalleViajeScreen` |
| Reserva confirmada / solicitud enviada (Abrir chat, Ver perfil, consejos) | `ReservaScreen` |
| Publicar un viaje (2 pasos, vehículo, aporte por plaza sugerido) | `PublicarTab` |
| Mapa y seguimiento (ruta, GPS, SOS, contacto de emergencia) | `ViajeScreen` |
| Chat y avisos | `ChatScreens`, `AvisosUsuarioScreens` |

## Procesos del 2.1 y cómo se aplican
- **Registro → verificación → aprobación/rechazo → corrección:** una cuenta nueva queda *pendiente*; solo tras aprobarse se habilitan las funciones.
- **Publicación:** valida datos completos, conductor y vehículo habilitados, fecha futura y plazas ≤ capacidad.
- **Solicitud → respuesta → reserva:** reserva de 1 o más plazas; se confirma solo con aceptación y cupo suficiente (operación atómica; ver prueba de concurrencia en `database/`).
- **Coordinación:** el chat se habilita únicamente con reserva confirmada.
- **Recorrido:** abordaje → en ruta (ubicación visible solo a participantes) → descenso.
- **Cierre:** aportes por pasajero que abordó, confirmación del conductor, calificaciones solo de viajes terminados y reporte de incidencias.

## Qué es simulado (y qué falta para producción)
- **Backend:** `ItzRepository` guarda todo en memoria. Se sustituye por una API sobre PostgreSQL (`database/`).
- **Mapa y GPS:** dibujo con ruta y vehículo simulado; falta Google Maps/OpenStreetMap, ubicación real y cálculo de ruta segura.
- **Notificaciones:** locales; falta Firebase Cloud Messaging para push con la app cerrada.
- **Verificación y recuperación de contraseña:** el botón "Verificar ahora" y el código en pantalla son solo demostración (`MODO_DEMO` en `ItzRepository`). La validación real requiere convenio con el ITZ y envío de correo.
- **Aporte sugerido:** usa supuestos editables (gasolina $24/L, 12 km/L, distancia estimada); revísalos.
- **Dominio de correo:** se asumió `@zacatepec.tecnm.mx` (constante `DOMINIO_ITZ`).
- Solo Android (el documento menciona también iOS).
