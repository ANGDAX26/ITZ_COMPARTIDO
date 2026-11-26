# Diccionario de datos · ITZ-Compartido

Generado a partir del esquema real (`schema.sql`, PostgreSQL 16). PK = llave primaria, FK = llave foránea.

## calificacion

Calificación entre participantes de un viaje terminado.

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_calificacion` | bigint | NO |  | PK |
| 2 | `viaje_id` | bigint | NO |  | FK -> viaje |
| 3 | `de_usuario_id` | bigint | NO |  | FK -> usuario |
| 4 | `a_usuario_id` | bigint | NO |  | FK -> usuario |
| 5 | `puntuacion` | smallint | NO |  |  |
| 6 | `comentario` | character varying(500) | NO | `''::character varying` |  |
| 7 | `creada_en` | timestamp with time zone | NO | `now()` |  |

## incidencia

Reportes de seguridad o funcionamiento y alertas SOS.

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_incidencia` | bigint | NO |  | PK |
| 2 | `viaje_id` | bigint | NO |  | FK -> viaje |
| 3 | `reporta_id` | bigint | NO |  | FK -> usuario |
| 4 | `relacionado_id` | bigint | SI |  | FK -> usuario |
| 5 | `tipo` | tipo_incidencia | NO |  |  |
| 6 | `descripcion` | text | NO |  |  |
| 7 | `lat` | numeric(9,6) | SI |  |  |
| 8 | `lon` | numeric(9,6) | SI |  |  |
| 9 | `estado` | estado_incidencia | NO | `'PENDIENTE'::estado_incidencia` |  |
| 10 | `creada_en` | timestamp with time zone | NO | `now()` |  |
| 11 | `atendida_en` | timestamp with time zone | SI |  |  |
| 12 | `atendida_por` | bigint | SI |  | FK -> usuario |

## mensaje

Mensajes del chat y mensajes del sistema entre conductor y pasajero.

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_mensaje` | bigint | NO |  | PK |
| 2 | `viaje_id` | bigint | NO |  | FK -> viaje |
| 3 | `de_usuario_id` | bigint | NO |  | FK -> usuario |
| 4 | `a_usuario_id` | bigint | NO |  | FK -> usuario |
| 5 | `contenido` | character varying(500) | NO |  |  |
| 6 | `sistema` | boolean | NO | `false` |  |
| 7 | `leido` | boolean | NO | `false` |  |
| 8 | `enviado_en` | timestamp with time zone | NO | `now()` |  |

## notificacion

Avisos para el usuario (solicitudes, reservas, cancelaciones, cambios).

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_notificacion` | bigint | NO |  | PK |
| 2 | `usuario_id` | bigint | NO |  | FK -> usuario |
| 3 | `titulo` | character varying(120) | NO |  |  |
| 4 | `mensaje` | character varying(500) | NO |  |  |
| 5 | `leida` | boolean | NO | `false` |  |
| 6 | `creada_en` | timestamp with time zone | NO | `now()` |  |

## pago

Aporte económico por pasajero generado al finalizar el viaje.

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_pago` | bigint | NO |  | PK |
| 2 | `viaje_id` | bigint | NO |  | FK -> viaje |
| 3 | `solicitud_id` | bigint | NO |  | FK -> solicitud, UNIQUE |
| 4 | `pasajero_id` | bigint | NO |  | FK -> usuario |
| 5 | `monto` | numeric(8,2) | NO |  |  |
| 6 | `estado` | estado_pago | NO | `'PENDIENTE'::estado_pago` |  |
| 7 | `creado_en` | timestamp with time zone | NO | `now()` |  |
| 8 | `confirmado_en` | timestamp with time zone | SI |  |  |

## solicitud

Solicitud / reserva de plazas de un pasajero en un viaje.

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_solicitud` | bigint | NO |  | PK |
| 2 | `viaje_id` | bigint | NO |  | FK -> viaje |
| 3 | `pasajero_id` | bigint | NO |  | FK -> usuario |
| 4 | `plazas` | smallint | NO |  |  |
| 5 | `estado` | estado_solicitud | NO | `'PENDIENTE'::estado_solicitud` |  |
| 6 | `abordo` | boolean | NO | `false` |  |
| 7 | `creada_en` | timestamp with time zone | NO | `now()` |  |
| 8 | `respondida_en` | timestamp with time zone | SI |  |  |

## ubicacion_viaje

Puntos GPS del viaje activo (seguimiento en tiempo real).

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_ubicacion` | bigint | NO |  | PK |
| 2 | `viaje_id` | bigint | NO |  | FK -> viaje |
| 3 | `usuario_id` | bigint | NO |  | FK -> usuario |
| 4 | `lat` | numeric(9,6) | NO |  |  |
| 5 | `lon` | numeric(9,6) | NO |  |  |
| 6 | `registrada_en` | timestamp with time zone | NO | `now()` |  |

## usuario

Personas de la comunidad ITZ (pasajeros, conductores y administradores).

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_usuario` | bigint | NO |  | PK |
| 2 | `auth_id` | uuid | SI |  | UNIQUE |
| 3 | `nombre` | character varying(120) | NO |  |  |
| 4 | `matricula` | character varying(10) | NO |  | UNIQUE |
| 5 | `correo_institucional` | character varying(120) | NO |  | UNIQUE |
| 6 | `password_hash` | text | NO |  |  |
| 7 | `rol` | rol_usuario | NO | `'PASAJERO'::rol_usuario` |  |
| 8 | `verificacion` | estado_verificacion | NO | `'PENDIENTE'::estado_verificacion` |  |
| 9 | `motivo_rechazo` | text | NO | `''::text` |  |
| 10 | `telefono` | character varying(10) | SI |  |  |
| 11 | `carrera` | character varying(80) | NO | `''::character varying` |  |
| 12 | `semestre` | smallint | NO | `0` |  |
| 13 | `contacto_emerg_nombre` | character varying(80) | NO | `''::character varying` |  |
| 14 | `contacto_emerg_tel` | character varying(10) | SI |  |  |
| 15 | `licencia` | character varying(30) | NO | `''::character varying` |  |
| 16 | `documentos_verificados` | boolean | NO | `false` |  |
| 17 | `suspendido` | boolean | NO | `false` |  |
| 18 | `suma_calificaciones` | integer | NO | `0` |  |
| 19 | `num_calificaciones` | integer | NO | `0` |  |
| 20 | `calificacion_prom` | numeric(3,2) | SI | ` CASE WHEN (num_calificaciones = 0) THEN (0)::numeric ELSE round(((suma_calificaciones)::numeric / (num_calificaciones)::numeric), 2) END` | generada |
| 21 | `viajes_realizados` | integer | NO | `0` |  |
| 22 | `creado_en` | timestamp with time zone | NO | `now()` |  |

## vehiculo

Vehículos registrados por los conductores (uno o más por conductor).

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_vehiculo` | bigint | NO |  | PK |
| 2 | `conductor_id` | bigint | NO |  | FK -> usuario |
| 3 | `placas` | character varying(12) | NO |  | UNIQUE |
| 4 | `modelo` | character varying(60) | NO |  |  |
| 5 | `color` | character varying(30) | NO |  |  |
| 6 | `capacidad_asientos` | smallint | NO |  |  |

## viaje

Recorridos publicados por conductores, con cupo, aporte por plaza y estado.

| # | Columna | Tipo | ¿Nulo? | Valor por defecto | Llave / restricción |
|---|---|---|---|---|---|
| 1 | `id_viaje` | bigint | NO |  | PK |
| 2 | `conductor_id` | bigint | NO |  | FK -> usuario, FK -> vehiculo |
| 3 | `vehiculo_id` | bigint | NO |  | FK -> vehiculo |
| 4 | `origen_nombre` | character varying(100) | NO |  |  |
| 5 | `origen_lat` | numeric(9,6) | NO |  |  |
| 6 | `origen_lon` | numeric(9,6) | NO |  |  |
| 7 | `destino_nombre` | character varying(100) | NO |  |  |
| 8 | `destino_lat` | numeric(9,6) | NO |  |  |
| 9 | `destino_lon` | numeric(9,6) | NO |  |  |
| 10 | `zona` | character varying(40) | NO |  |  |
| 11 | `fecha` | date | NO |  |  |
| 12 | `hora_salida` | time without time zone | NO |  |  |
| 13 | `plazas_ofrecidas` | smallint | NO |  |  |
| 14 | `plazas_disponibles` | smallint | NO |  |  |
| 15 | `aporte_por_plaza` | numeric(8,2) | NO |  |  |
| 16 | `accesible` | boolean | NO | `false` |  |
| 17 | `equipaje` | boolean | NO | `false` |  |
| 18 | `estado` | estado_viaje | NO | `'PROGRAMADO'::estado_viaje` |  |
| 19 | `fase` | fase_viaje | SI |  |  |
| 20 | `distancia_km` | numeric(6,1) | NO | `0` |  |
| 21 | `duracion_min` | integer | NO | `0` |  |
| 22 | `nivel_riesgo` | character varying(5) | NO | `'BAJO'::character varying` |  |
| 23 | `ruta_polyline` | text | SI |  |  |
| 24 | `creado_en` | timestamp with time zone | NO | `now()` |  |

## Relaciones

| Tabla | Referencia a |
|---|---|
| calificacion | usuario |
| calificacion | viaje |
| incidencia | usuario |
| incidencia | viaje |
| mensaje | usuario |
| mensaje | viaje |
| notificacion | usuario |
| pago | solicitud |
| pago | usuario |
| pago | viaje |
| solicitud | usuario |
| solicitud | viaje |
| ubicacion_viaje | usuario |
| ubicacion_viaje | viaje |
| vehiculo | usuario |
| viaje | usuario |
| viaje | vehiculo |
