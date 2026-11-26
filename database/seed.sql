-- Datos de demostración (mismos usuarios de la app). Contraseñas con bcrypt (pgcrypto).
INSERT INTO usuario (nombre, matricula, correo_institucional, password_hash, rol, verificacion, carrera, semestre, licencia, documentos_verificados, suma_calificaciones, num_calificaciones, viajes_realizados, contacto_emerg_nombre, contacto_emerg_tel) VALUES
 ('Administración ITZ', '10000001', 'admin@zacatepec.tecnm.mx',  crypt('admin123', gen_salt('bf')), 'ADMIN',     'APROBADA',  '', 0, '', TRUE, 0, 0, 0, '', NULL),
 ('Carlos Ramírez',     '21090101', 'carlos@zacatepec.tecnm.mx',  crypt('123456',   gen_salt('bf')), 'CONDUCTOR', 'APROBADA',  'Ing. en Sistemas Computacionales', 7, 'MOR123456', TRUE, 56, 12, 38, 'Familiar', '7341112200'),
 ('Luis Herrera',       '21090102', 'luis@zacatepec.tecnm.mx',    crypt('123456',   gen_salt('bf')), 'CONDUCTOR', 'APROBADA',  'Ing. Industrial', 9, 'MOR654321', TRUE, 34, 8, 21, 'Familiar', '7341223300'),
 ('Sofía Vargas',       '21090145', 'sofia@zacatepec.tecnm.mx',   crypt('123456',   gen_salt('bf')), 'PASAJERO',  'APROBADA',  'Ing. en Sistemas Computacionales', 5, '', FALSE, 24, 5, 5, 'Familiar', '7341334400'),
 ('Mariana Torres',     '21090160', 'mariana@zacatepec.tecnm.mx', crypt('123456',   gen_salt('bf')), 'CONDUCTOR', 'APROBADA',  'Ing. Civil', 3, 'MOR987654', FALSE, 0, 0, 0, '', NULL),
 ('Pedro Solís',        '21090170', 'pedro@zacatepec.tecnm.mx',   crypt('123456',   gen_salt('bf')), 'PASAJERO',  'PENDIENTE', 'Ing. en Sistemas Computacionales', 1, '', FALSE, 0, 0, 0, '', NULL);

INSERT INTO vehiculo (conductor_id, placas, modelo, color, capacidad_asientos) VALUES
 (2, 'XYZ-123-A', 'Nissan Versa',   'Gris',   4),
 (2, 'LKM-4821',  'Toyota Yaris',   'Blanco', 3),
 (3, 'ABC-456-B', 'Chevrolet Aveo', 'Rojo',   3),
 (5, 'DEF-789-C', 'Kia Rio',        'Azul',   4);

INSERT INTO viaje (conductor_id, vehiculo_id, origen_nombre, origen_lat, origen_lon, destino_nombre, destino_lat, destino_lon, zona, fecha, hora_salida, plazas_ofrecidas, plazas_disponibles, aporte_por_plaza, accesible, equipaje, distancia_km, duracion_min) VALUES
 (2, 1, 'Jojutla centro',     18.615000, -99.183000, 'ITZ (Zacatepec)',  18.654400, -99.185300, 'Jojutla',    CURRENT_DATE + 1, '07:00', 3, 3, 25.00, FALSE, FALSE, 5.9, 7),
 (3, 3, 'Cuautla centro',     18.812000, -98.954000, 'ITZ (Zacatepec)',  18.654400, -99.185300, 'Cuautla',    CURRENT_DATE + 1, '06:30', 2, 2, 55.00, FALSE, TRUE, 38.0, 50),
 (3, 3, 'Cuernavaca centro',  18.918600, -99.234200, 'ITZ (Zacatepec)',  18.654400, -99.185300, 'Cuernavaca', CURRENT_DATE + 2, '06:00', 2, 2, 60.00, TRUE, FALSE, 38.9, 51);
