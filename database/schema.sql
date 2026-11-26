-- =====================================================================
-- ITZ-Compartido · Esquema de base de datos (PostgreSQL 15+)
-- Diseño de datos (2.3). Probado en PostgreSQL 16.
-- Ejecutar completo sobre una base vacía: psql -d itz_compartido -f schema.sql
-- =====================================================================
CREATE EXTENSION IF NOT EXISTS pgcrypto;   -- hash de contraseñas (bcrypt) en los datos de ejemplo

-- ---------- Tipos enumerados ----------
CREATE TYPE rol_usuario        AS ENUM ('PASAJERO', 'CONDUCTOR', 'ADMIN');
CREATE TYPE estado_verificacion AS ENUM ('PENDIENTE', 'APROBADA', 'RECHAZADA');
CREATE TYPE estado_viaje       AS ENUM ('PROGRAMADO', 'EN_CURSO', 'FINALIZADO', 'CANCELADO');
CREATE TYPE fase_viaje         AS ENUM ('ABORDAJE', 'EN_RUTA');
CREATE TYPE estado_solicitud   AS ENUM ('PENDIENTE', 'ACEPTADA', 'RECHAZADA', 'CANCELADA');
CREATE TYPE estado_pago        AS ENUM ('PENDIENTE', 'CONFIRMADO');
CREATE TYPE tipo_incidencia    AS ENUM ('SOS', 'SEGURIDAD', 'FUNCIONAMIENTO');
CREATE TYPE estado_incidencia  AS ENUM ('PENDIENTE', 'ATENDIDA');

-- ---------- USUARIO ----------
CREATE TABLE usuario (
    id_usuario              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    auth_id                 UUID UNIQUE,                       -- id del proveedor de autenticación (p. ej. Supabase Auth), opcional
    nombre                  VARCHAR(120) NOT NULL CHECK (length(trim(nombre)) >= 5),
    matricula               VARCHAR(10)  NOT NULL UNIQUE CHECK (matricula ~ '^[0-9]{6,10}$'),
    correo_institucional    VARCHAR(120) NOT NULL UNIQUE
                            CHECK (correo_institucional = lower(correo_institucional)
                               AND correo_institucional ~ '^[^@\s]+@zacatepec\.tecnm\.mx$'),
    password_hash           TEXT NOT NULL,                      -- nunca la contraseña en claro (bcrypt/argon2)
    rol                     rol_usuario NOT NULL DEFAULT 'PASAJERO',
    verificacion            estado_verificacion NOT NULL DEFAULT 'PENDIENTE',
    motivo_rechazo          TEXT NOT NULL DEFAULT '',
    telefono                VARCHAR(10) CHECK (telefono IS NULL OR telefono ~ '^[0-9]{10}$'),
    carrera                 VARCHAR(80) NOT NULL DEFAULT '',
    semestre                SMALLINT NOT NULL DEFAULT 0 CHECK (semestre BETWEEN 0 AND 14),
    contacto_emerg_nombre   VARCHAR(80) NOT NULL DEFAULT '',
    contacto_emerg_tel      VARCHAR(10) CHECK (contacto_emerg_tel IS NULL OR contacto_emerg_tel ~ '^[0-9]{10}$'),
    licencia                VARCHAR(30) NOT NULL DEFAULT '',
    documentos_verificados  BOOLEAN NOT NULL DEFAULT FALSE,
    suspendido              BOOLEAN NOT NULL DEFAULT FALSE,
    suma_calificaciones     INTEGER NOT NULL DEFAULT 0 CHECK (suma_calificaciones >= 0),
    num_calificaciones      INTEGER NOT NULL DEFAULT 0 CHECK (num_calificaciones >= 0),
    -- promedio calculado por la base de datos (exacto, sin deriva por redondeos sucesivos)
    calificacion_prom       NUMERIC(3,2) GENERATED ALWAYS AS (
                                CASE WHEN num_calificaciones = 0 THEN 0
                                     ELSE round(suma_calificaciones::numeric / num_calificaciones, 2) END) STORED,
    viajes_realizados       INTEGER NOT NULL DEFAULT 0 CHECK (viajes_realizados >= 0),
    creado_en               TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT contacto_requiere_nombre CHECK (contacto_emerg_tel IS NULL OR contacto_emerg_nombre <> ''),
    CONSTRAINT suma_coherente CHECK (suma_calificaciones BETWEEN num_calificaciones AND 5 * num_calificaciones OR num_calificaciones = 0)
);

-- ---------- VEHICULO ----------
CREATE TABLE vehiculo (
    id_vehiculo        BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conductor_id       BIGINT NOT NULL REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    placas             VARCHAR(12) NOT NULL UNIQUE,
    modelo             VARCHAR(60) NOT NULL,
    color              VARCHAR(30) NOT NULL,
    capacidad_asientos SMALLINT NOT NULL CHECK (capacidad_asientos BETWEEN 1 AND 6),
    UNIQUE (id_vehiculo, conductor_id)           -- permite la llave foránea compuesta de viaje
);
CREATE INDEX idx_vehiculo_conductor ON vehiculo(conductor_id);

-- ---------- VIAJE ----------
CREATE TABLE viaje (
    id_viaje            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    conductor_id        BIGINT NOT NULL REFERENCES usuario(id_usuario),
    vehiculo_id         BIGINT NOT NULL,
    origen_nombre       VARCHAR(100) NOT NULL,
    origen_lat          NUMERIC(9,6) NOT NULL CHECK (origen_lat BETWEEN -90 AND 90),
    origen_lon          NUMERIC(9,6) NOT NULL CHECK (origen_lon BETWEEN -180 AND 180),
    destino_nombre      VARCHAR(100) NOT NULL,
    destino_lat         NUMERIC(9,6) NOT NULL CHECK (destino_lat BETWEEN -90 AND 90),
    destino_lon         NUMERIC(9,6) NOT NULL CHECK (destino_lon BETWEEN -180 AND 180),
    zona                VARCHAR(40) NOT NULL,
    fecha               DATE NOT NULL,
    hora_salida         TIME NOT NULL,
    plazas_ofrecidas    SMALLINT NOT NULL CHECK (plazas_ofrecidas BETWEEN 1 AND 6),
    plazas_disponibles  SMALLINT NOT NULL,
    aporte_por_plaza    NUMERIC(8,2) NOT NULL CHECK (aporte_por_plaza > 0),
    accesible           BOOLEAN NOT NULL DEFAULT FALSE,
    equipaje            BOOLEAN NOT NULL DEFAULT FALSE,
    estado              estado_viaje NOT NULL DEFAULT 'PROGRAMADO',
    fase                fase_viaje,
    distancia_km        NUMERIC(6,1) NOT NULL DEFAULT 0 CHECK (distancia_km >= 0),
    duracion_min        INTEGER NOT NULL DEFAULT 0 CHECK (duracion_min >= 0),
    nivel_riesgo        VARCHAR(5) NOT NULL DEFAULT 'BAJO' CHECK (nivel_riesgo IN ('BAJO', 'MEDIO', 'ALTO')),
    ruta_polyline       TEXT,                                 -- ruta codificada de la API de mapas
    creado_en           TIMESTAMPTZ NOT NULL DEFAULT now(),
    -- el vehículo debe pertenecer al conductor que publica el viaje
    FOREIGN KEY (vehiculo_id, conductor_id) REFERENCES vehiculo(id_vehiculo, conductor_id),
    -- las plazas confirmadas no pueden superar la capacidad publicada
    CONSTRAINT plazas_validas CHECK (plazas_disponibles BETWEEN 0 AND plazas_ofrecidas),
    CONSTRAINT fase_solo_en_curso CHECK (fase IS NULL OR estado = 'EN_CURSO')
);
CREATE INDEX idx_viaje_busqueda  ON viaje(fecha, estado, hora_salida);
CREATE INDEX idx_viaje_conductor ON viaje(conductor_id);

-- ---------- SOLICITUD (reserva) ----------
CREATE TABLE solicitud (
    id_solicitud  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id      BIGINT NOT NULL REFERENCES viaje(id_viaje) ON DELETE CASCADE,
    pasajero_id   BIGINT NOT NULL REFERENCES usuario(id_usuario),
    plazas        SMALLINT NOT NULL CHECK (plazas BETWEEN 1 AND 6),
    estado        estado_solicitud NOT NULL DEFAULT 'PENDIENTE',
    abordo        BOOLEAN NOT NULL DEFAULT FALSE,
    creada_en     TIMESTAMPTZ NOT NULL DEFAULT now(),
    respondida_en TIMESTAMPTZ
);
-- un pasajero solo puede tener una solicitud activa por viaje
CREATE UNIQUE INDEX uq_solicitud_activa ON solicitud(viaje_id, pasajero_id)
    WHERE estado IN ('PENDIENTE', 'ACEPTADA');
CREATE INDEX idx_solicitud_pasajero ON solicitud(pasajero_id, estado);

-- ---------- PAGO (apoyo económico) ----------
CREATE TABLE pago (
    id_pago      BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id     BIGINT NOT NULL REFERENCES viaje(id_viaje),
    solicitud_id BIGINT NOT NULL UNIQUE REFERENCES solicitud(id_solicitud),
    pasajero_id  BIGINT NOT NULL REFERENCES usuario(id_usuario),
    monto        NUMERIC(8,2) NOT NULL CHECK (monto >= 0),
    estado       estado_pago NOT NULL DEFAULT 'PENDIENTE',
    creado_en    TIMESTAMPTZ NOT NULL DEFAULT now(),
    confirmado_en TIMESTAMPTZ
);
CREATE INDEX idx_pago_viaje ON pago(viaje_id);

-- ---------- CALIFICACION ----------
CREATE TABLE calificacion (
    id_calificacion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id        BIGINT NOT NULL REFERENCES viaje(id_viaje),
    de_usuario_id   BIGINT NOT NULL REFERENCES usuario(id_usuario),
    a_usuario_id    BIGINT NOT NULL REFERENCES usuario(id_usuario),
    puntuacion      SMALLINT NOT NULL CHECK (puntuacion BETWEEN 1 AND 5),
    comentario      VARCHAR(500) NOT NULL DEFAULT '',
    creada_en       TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (viaje_id, de_usuario_id, a_usuario_id),
    CHECK (de_usuario_id <> a_usuario_id)
);

-- ---------- MENSAJE (chat) ----------
CREATE TABLE mensaje (
    id_mensaje    BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id      BIGINT NOT NULL REFERENCES viaje(id_viaje) ON DELETE CASCADE,
    de_usuario_id BIGINT NOT NULL REFERENCES usuario(id_usuario),
    a_usuario_id  BIGINT NOT NULL REFERENCES usuario(id_usuario),
    contenido     VARCHAR(500) NOT NULL CHECK (length(trim(contenido)) > 0),
    sistema       BOOLEAN NOT NULL DEFAULT FALSE,
    leido         BOOLEAN NOT NULL DEFAULT FALSE,
    enviado_en    TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (de_usuario_id <> a_usuario_id)
);
CREATE INDEX idx_mensaje_conversacion ON mensaje(viaje_id, de_usuario_id, a_usuario_id, id_mensaje);
CREATE INDEX idx_mensaje_sin_leer     ON mensaje(a_usuario_id) WHERE NOT leido;

-- ---------- NOTIFICACION ----------
CREATE TABLE notificacion (
    id_notificacion BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    usuario_id      BIGINT NOT NULL REFERENCES usuario(id_usuario) ON DELETE CASCADE,
    titulo          VARCHAR(120) NOT NULL,
    mensaje         VARCHAR(500) NOT NULL,
    leida           BOOLEAN NOT NULL DEFAULT FALSE,
    creada_en       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_notificacion_usuario ON notificacion(usuario_id, leida, creada_en DESC);

-- ---------- INCIDENCIA (incluye alertas SOS) ----------
CREATE TABLE incidencia (
    id_incidencia  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id       BIGINT NOT NULL REFERENCES viaje(id_viaje),
    reporta_id     BIGINT NOT NULL REFERENCES usuario(id_usuario),
    relacionado_id BIGINT REFERENCES usuario(id_usuario),
    tipo           tipo_incidencia NOT NULL,
    descripcion    TEXT NOT NULL CHECK (length(trim(descripcion)) >= 10),
    lat            NUMERIC(9,6),
    lon            NUMERIC(9,6),
    estado         estado_incidencia NOT NULL DEFAULT 'PENDIENTE',
    creada_en      TIMESTAMPTZ NOT NULL DEFAULT now(),
    atendida_en    TIMESTAMPTZ,
    atendida_por   BIGINT REFERENCES usuario(id_usuario)
);
CREATE INDEX idx_incidencia_estado ON incidencia(estado, tipo, creada_en DESC);

-- ---------- UBICACION_VIAJE (seguimiento GPS) ----------
CREATE TABLE ubicacion_viaje (
    id_ubicacion  BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    viaje_id      BIGINT NOT NULL REFERENCES viaje(id_viaje) ON DELETE CASCADE,
    usuario_id    BIGINT NOT NULL REFERENCES usuario(id_usuario),
    lat           NUMERIC(9,6) NOT NULL,
    lon           NUMERIC(9,6) NOT NULL,
    registrada_en TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_ubicacion_viaje ON ubicacion_viaje(viaje_id, registrada_en DESC);
-- Política sugerida de privacidad: conservar solo el viaje activo y borrar lo demás (p. ej. job diario).

-- =====================================================================
-- REGLAS DE NEGOCIO EN LA BASE DE DATOS
-- =====================================================================

-- Las plazas ofrecidas no pueden superar la capacidad del vehículo; solo conductores validados publican.
CREATE FUNCTION fn_validar_viaje() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE cap SMALLINT; u usuario%ROWTYPE;
BEGIN
    SELECT * INTO u FROM usuario WHERE id_usuario = NEW.conductor_id;
    IF u.rol <> 'CONDUCTOR' OR u.verificacion <> 'APROBADA' OR NOT u.documentos_verificados OR u.suspendido THEN
        RAISE EXCEPTION 'El conductor no está habilitado para publicar viajes';
    END IF;
    SELECT capacidad_asientos INTO cap FROM vehiculo WHERE id_vehiculo = NEW.vehiculo_id;
    IF NEW.plazas_ofrecidas > cap THEN
        RAISE EXCEPTION 'Las plazas ofrecidas (%) superan la capacidad del vehículo (%)', NEW.plazas_ofrecidas, cap;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_validar_viaje BEFORE INSERT ON viaje FOR EACH ROW EXECUTE FUNCTION fn_validar_viaje();

-- Un pasajero no puede reservar su propio viaje ni uno que no admite solicitudes; pasajero verificado.
CREATE FUNCTION fn_validar_solicitud() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE v viaje%ROWTYPE; p usuario%ROWTYPE;
BEGIN
    SELECT * INTO v FROM viaje WHERE id_viaje = NEW.viaje_id;
    SELECT * INTO p FROM usuario WHERE id_usuario = NEW.pasajero_id;
    IF v.conductor_id = NEW.pasajero_id THEN RAISE EXCEPTION 'No puedes reservar tu propio viaje'; END IF;
    IF v.estado <> 'PROGRAMADO' THEN RAISE EXCEPTION 'El viaje ya no admite solicitudes'; END IF;
    IF p.verificacion <> 'APROBADA' OR p.suspendido THEN RAISE EXCEPTION 'La cuenta del pasajero no está habilitada'; END IF;
    IF NEW.plazas > v.plazas_disponibles THEN
        RAISE EXCEPTION 'Solo quedan % plazas disponibles', v.plazas_disponibles;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_validar_solicitud BEFORE INSERT ON solicitud FOR EACH ROW EXECUTE FUNCTION fn_validar_solicitud();

-- Aceptar una solicitud: bloquea la fila del viaje para impedir reservas simultáneas que excedan el cupo.
CREATE FUNCTION aceptar_solicitud(p_solicitud BIGINT) RETURNS void LANGUAGE plpgsql AS $$
DECLARE s solicitud%ROWTYPE; v viaje%ROWTYPE;
BEGIN
    SELECT * INTO s FROM solicitud WHERE id_solicitud = p_solicitud FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Solicitud no encontrada'; END IF;
    SELECT * INTO v FROM viaje WHERE id_viaje = s.viaje_id FOR UPDATE;      -- serializa las aceptaciones del mismo viaje
    IF s.estado <> 'PENDIENTE' THEN RAISE EXCEPTION 'La solicitud ya fue atendida'; END IF;
    IF v.estado <> 'PROGRAMADO' THEN RAISE EXCEPTION 'El viaje ya no está programado'; END IF;
    IF s.plazas > v.plazas_disponibles THEN RAISE EXCEPTION 'Ya no hay plazas suficientes'; END IF;
    UPDATE viaje SET plazas_disponibles = plazas_disponibles - s.plazas WHERE id_viaje = v.id_viaje;
    UPDATE solicitud SET estado = 'ACEPTADA', respondida_en = now() WHERE id_solicitud = s.id_solicitud;
    INSERT INTO mensaje(viaje_id, de_usuario_id, a_usuario_id, contenido, sistema)
        VALUES (v.id_viaje, v.conductor_id, s.pasajero_id, 'Reserva confirmada. Coordinen aquí el punto de encuentro.', TRUE);
    INSERT INTO notificacion(usuario_id, titulo, mensaje)
        VALUES (s.pasajero_id, 'Reserva confirmada', 'Tu solicitud fue aceptada.');
END $$;

CREATE FUNCTION rechazar_solicitud(p_solicitud BIGINT) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    UPDATE solicitud SET estado = 'RECHAZADA', respondida_en = now()
     WHERE id_solicitud = p_solicitud AND estado = 'PENDIENTE';
    IF NOT FOUND THEN RAISE EXCEPTION 'La solicitud no está pendiente'; END IF;
END $$;

-- Cancelar una solicitud: si estaba aceptada, devuelve las plazas al viaje.
CREATE FUNCTION cancelar_solicitud(p_solicitud BIGINT) RETURNS void LANGUAGE plpgsql AS $$
DECLARE s solicitud%ROWTYPE; v viaje%ROWTYPE;
BEGIN
    SELECT * INTO s FROM solicitud WHERE id_solicitud = p_solicitud FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Solicitud no encontrada'; END IF;
    SELECT * INTO v FROM viaje WHERE id_viaje = s.viaje_id FOR UPDATE;
    IF v.estado <> 'PROGRAMADO' THEN RAISE EXCEPTION 'El viaje ya inició o terminó'; END IF;
    IF s.estado NOT IN ('PENDIENTE', 'ACEPTADA') THEN RAISE EXCEPTION 'La solicitud ya no está activa'; END IF;
    IF s.estado = 'ACEPTADA' THEN
        UPDATE viaje SET plazas_disponibles = LEAST(plazas_ofrecidas, plazas_disponibles + s.plazas) WHERE id_viaje = v.id_viaje;
    END IF;
    UPDATE solicitud SET estado = 'CANCELADA', respondida_en = now() WHERE id_solicitud = p_solicitud;
END $$;

-- Cancelar un viaje programado: cancela solicitudes activas.
CREATE FUNCTION cancelar_viaje(p_viaje BIGINT) RETURNS void LANGUAGE plpgsql AS $$
DECLARE v viaje%ROWTYPE;
BEGIN
    SELECT * INTO v FROM viaje WHERE id_viaje = p_viaje FOR UPDATE;
    IF NOT FOUND THEN RAISE EXCEPTION 'Viaje no encontrado'; END IF;
    IF v.estado <> 'PROGRAMADO' THEN RAISE EXCEPTION 'Solo se pueden cancelar viajes programados'; END IF;
    INSERT INTO notificacion(usuario_id, titulo, mensaje)
        SELECT pasajero_id, 'Viaje cancelado', 'El conductor canceló el viaje.'
          FROM solicitud WHERE viaje_id = p_viaje AND estado IN ('PENDIENTE', 'ACEPTADA');
    UPDATE solicitud SET estado = 'CANCELADA', respondida_en = now()
     WHERE viaje_id = p_viaje AND estado IN ('PENDIENTE', 'ACEPTADA');
    UPDATE viaje SET estado = 'CANCELADO' WHERE id_viaje = p_viaje;
END $$;

-- Ciclo del recorrido: abordaje -> en ruta -> descenso (finalizar)
CREATE FUNCTION iniciar_viaje(p_viaje BIGINT) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM solicitud WHERE viaje_id = p_viaje AND estado = 'ACEPTADA') THEN
        RAISE EXCEPTION 'Aún no hay pasajeros con reserva confirmada';
    END IF;
    UPDATE viaje SET estado = 'EN_CURSO', fase = 'ABORDAJE' WHERE id_viaje = p_viaje AND estado = 'PROGRAMADO';
    IF NOT FOUND THEN RAISE EXCEPTION 'El viaje no está programado'; END IF;
END $$;

CREATE FUNCTION iniciar_recorrido(p_viaje BIGINT) RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM solicitud WHERE viaje_id = p_viaje AND estado = 'ACEPTADA' AND abordo) THEN
        RAISE EXCEPTION 'Marca al menos un pasajero como abordado';
    END IF;
    UPDATE viaje SET fase = 'EN_RUTA' WHERE id_viaje = p_viaje AND estado = 'EN_CURSO' AND fase = 'ABORDAJE';
    IF NOT FOUND THEN RAISE EXCEPTION 'El viaje no está en abordaje'; END IF;
END $$;

-- Descenso: cierra el viaje, genera los aportes de quienes abordaron y actualiza contadores.
CREATE FUNCTION finalizar_viaje(p_viaje BIGINT) RETURNS void LANGUAGE plpgsql AS $$
DECLARE v viaje%ROWTYPE;
BEGIN
    SELECT * INTO v FROM viaje WHERE id_viaje = p_viaje FOR UPDATE;
    IF NOT FOUND OR v.estado <> 'EN_CURSO' OR v.fase IS DISTINCT FROM 'EN_RUTA' THEN
        RAISE EXCEPTION 'El viaje no está en ruta';
    END IF;
    INSERT INTO pago(viaje_id, solicitud_id, pasajero_id, monto)
        SELECT p_viaje, id_solicitud, pasajero_id, plazas * v.aporte_por_plaza
          FROM solicitud WHERE viaje_id = p_viaje AND estado = 'ACEPTADA' AND abordo;
    UPDATE usuario SET viajes_realizados = viajes_realizados + 1
     WHERE id_usuario = v.conductor_id
        OR id_usuario IN (SELECT pasajero_id FROM solicitud WHERE viaje_id = p_viaje AND estado = 'ACEPTADA' AND abordo);
    UPDATE viaje SET estado = 'FINALIZADO', fase = NULL WHERE id_viaje = p_viaje;
END $$;

-- Calificaciones: solo en viajes terminados y entre participantes que viajaron; actualiza el promedio.
CREATE FUNCTION fn_validar_calificacion() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE v viaje%ROWTYPE;
BEGIN
    SELECT * INTO v FROM viaje WHERE id_viaje = NEW.viaje_id;
    IF v.estado <> 'FINALIZADO' THEN RAISE EXCEPTION 'Solo se puede calificar un viaje terminado'; END IF;
    IF NOT ( (NEW.de_usuario_id = v.conductor_id OR EXISTS (SELECT 1 FROM solicitud s WHERE s.viaje_id = v.id_viaje
                 AND s.pasajero_id = NEW.de_usuario_id AND s.estado = 'ACEPTADA' AND s.abordo))
         AND (NEW.a_usuario_id  = v.conductor_id OR EXISTS (SELECT 1 FROM solicitud s WHERE s.viaje_id = v.id_viaje
                 AND s.pasajero_id = NEW.a_usuario_id  AND s.estado = 'ACEPTADA' AND s.abordo)) ) THEN
        RAISE EXCEPTION 'Solo los participantes del viaje pueden calificarse';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_validar_calificacion BEFORE INSERT ON calificacion FOR EACH ROW EXECUTE FUNCTION fn_validar_calificacion();

CREATE FUNCTION fn_actualizar_promedio() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    UPDATE usuario
       SET num_calificaciones = num_calificaciones + 1,
           suma_calificaciones = suma_calificaciones + NEW.puntuacion
     WHERE id_usuario = NEW.a_usuario_id;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_actualizar_promedio AFTER INSERT ON calificacion FOR EACH ROW EXECUTE FUNCTION fn_actualizar_promedio();

-- El chat solo existe entre el conductor y un pasajero con reserva confirmada (viaje no cancelado).
CREATE FUNCTION fn_validar_mensaje() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE v viaje%ROWTYPE; pas BIGINT;
BEGIN
    SELECT * INTO v FROM viaje WHERE id_viaje = NEW.viaje_id;
    IF v.estado = 'CANCELADO' AND NOT NEW.sistema THEN RAISE EXCEPTION 'El chat no está disponible en viajes cancelados'; END IF;
    IF NOT NEW.sistema THEN
        pas := CASE WHEN v.conductor_id = NEW.de_usuario_id THEN NEW.a_usuario_id
                    WHEN v.conductor_id = NEW.a_usuario_id  THEN NEW.de_usuario_id END;
        IF pas IS NULL OR NOT EXISTS (SELECT 1 FROM solicitud WHERE viaje_id = v.id_viaje AND pasajero_id = pas AND estado = 'ACEPTADA') THEN
            RAISE EXCEPTION 'El chat se habilita cuando existe una reserva confirmada';
        END IF;
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_validar_mensaje BEFORE INSERT ON mensaje FOR EACH ROW EXECUTE FUNCTION fn_validar_mensaje();

-- =====================================================================
-- VISTAS
-- =====================================================================
CREATE VIEW v_viajes_disponibles AS
SELECT v.id_viaje, v.fecha, v.hora_salida, v.origen_nombre, v.destino_nombre, v.zona,
       v.plazas_disponibles, v.aporte_por_plaza, v.accesible, v.equipaje, v.duracion_min,
       u.id_usuario AS conductor_id, u.nombre AS conductor, u.calificacion_prom, u.viajes_realizados,
       ve.modelo, ve.color
  FROM viaje v
  JOIN usuario u  ON u.id_usuario = v.conductor_id AND NOT u.suspendido
  JOIN vehiculo ve ON ve.id_vehiculo = v.vehiculo_id
 WHERE v.estado = 'PROGRAMADO' AND v.plazas_disponibles > 0
   AND (v.fecha + v.hora_salida) > localtimestamp;

CREATE VIEW v_reporte_uso AS
SELECT (SELECT count(*) FROM usuario WHERE rol <> 'ADMIN')                     AS usuarios,
       (SELECT count(*) FROM usuario WHERE rol = 'CONDUCTOR')                  AS conductores,
       (SELECT count(*) FROM usuario WHERE verificacion = 'PENDIENTE')         AS cuentas_pendientes,
       (SELECT count(*) FROM viaje)                                            AS viajes_publicados,
       (SELECT count(*) FROM viaje WHERE estado = 'FINALIZADO')                AS viajes_finalizados,
       (SELECT count(*) FROM solicitud)                                        AS solicitudes,
       (SELECT coalesce(round(avg(puntuacion), 2), 0) FROM calificacion)       AS calificacion_global,
       (SELECT count(*) FROM incidencia WHERE estado = 'PENDIENTE')            AS incidencias_pendientes;
