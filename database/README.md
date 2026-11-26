# Base de datos · ITZ-Compartido

PostgreSQL 15+ (probado en 16).

| Archivo | Contenido |
|---|---|
| `schema.sql` | 10 tablas, restricciones, índices, 8 funciones/triggers de reglas de negocio y 2 vistas |
| `seed.sql` | Datos de demostración (los mismos usuarios de la app; contraseñas con bcrypt vía pgcrypto) |
| `diccionario_datos.md` | Diccionario de datos generado del esquema real |
| `er_diagrama.png` | Diagrama entidad-relación generado del esquema real |

```bash
createdb itz_compartido
psql -d itz_compartido -v ON_ERROR_STOP=1 -f schema.sql
psql -d itz_compartido -v ON_ERROR_STOP=1 -f seed.sql
```

## Reglas del documento (2.2 y 2.3) que impone la base de datos
- Plazas confirmadas ≤ capacidad: `CHECK`, trigger de vehículo y función `aceptar_solicitud` (bloquea la fila del viaje con `FOR UPDATE`).
- Sin reservas simultáneas que excedan el cupo: probado con dos sesiones concurrentes (la segunda recibe "Ya no hay plazas suficientes").
- El vehículo debe ser del conductor del viaje: llave foránea compuesta `(vehiculo_id, conductor_id)`.
- Una solicitud activa por pasajero y viaje: índice único parcial.
- Calificación solo de un viaje terminado y entre participantes que viajaron; promedio como columna calculada.
- Chat solo con reserva confirmada y viaje no cancelado.
- Correo institucional, matrícula y teléfonos validados con `CHECK`.

## Pruebas realizadas
45 verificaciones de reglas y una prueba de concurrencia, todas correctas en PostgreSQL 16.
