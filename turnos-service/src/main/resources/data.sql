-- Datos iniciales de CoreBarber (barbería masculina).
-- Idempotente: se ejecuta en cada arranque sin duplicar registros.

INSERT INTO barbero (id, nombres, apellidos, telefono, email, especialidad, anios_experiencia, activo) VALUES
  (1, 'Andrés', 'Restrepo', '3001234567', 'andres.restrepo@corebarber.com', 'Fades y degradados', 8, true),
  (2, 'Julián', 'Morales', '3012345678', 'julian.morales@corebarber.com', 'Barba y afeitado clásico con navaja', 12, true),
  (3, 'Camilo', 'Torres', '3023456789', 'camilo.torres@corebarber.com', 'Cortes con tijera y diseños', 5, true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO servicio (id, nombre, descripcion, precio, duracion_minutos, activo) VALUES
  (1, 'Corte clásico', 'Corte tradicional con máquina y tijera, lavado incluido', 25000, 30, true),
  (2, 'Fade / Degradado', 'Degradado bajo, medio o alto con acabado a navaja', 30000, 45, true),
  (3, 'Corte con tijera', 'Corte texturizado trabajado completamente a tijera', 35000, 45, true),
  (4, 'Perfilado de barba', 'Delineado y rebaje de barba con aceite hidratante', 18000, 30, true),
  (5, 'Afeitado clásico', 'Afeitado con navaja, toalla caliente y bálsamo', 28000, 30, true),
  (6, 'Combo corte + barba', 'Corte a elección más perfilado de barba', 45000, 60, true),
  (7, 'Diseño / líneas', 'Líneas o diseño personalizado con navaja', 10000, 15, true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO cliente (id, nombres, apellidos, telefono, email, fecha_nacimiento, fecha_registro) VALUES
  (1, 'Santiago', 'Gómez', '3101112233', 'santiago.gomez@mail.com', '1995-04-12', NOW()),
  (2, 'Mateo', 'Rodríguez', '3112223344', 'mateo.rodriguez@mail.com', '1990-09-30', NOW()),
  (3, 'Sebastián', 'López', '3123334455', 'sebastian.lopez@mail.com', '2001-01-18', NOW()),
  (4, 'Daniel', 'Martínez', '3134445566', 'daniel.martinez@mail.com', '1987-07-05', NOW()),
  (5, 'Nicolás', 'Hernández', '3145556677', 'nicolas.hernandez@mail.com', '1999-11-22', NOW())
ON CONFLICT (id) DO NOTHING;

INSERT INTO horario_barbero (id, barbero_id, dia_semana, hora_inicio, hora_fin) VALUES
  (1, 1, 'MONDAY', '09:00', '19:00'),
  (2, 1, 'TUESDAY', '09:00', '19:00'),
  (3, 1, 'WEDNESDAY', '09:00', '19:00'),
  (4, 1, 'THURSDAY', '09:00', '19:00'),
  (5, 1, 'FRIDAY', '09:00', '19:00'),
  (6, 1, 'SATURDAY', '08:00', '18:00'),
  (7, 2, 'TUESDAY', '10:00', '20:00'),
  (8, 2, 'WEDNESDAY', '10:00', '20:00'),
  (9, 2, 'THURSDAY', '10:00', '20:00'),
  (10, 2, 'FRIDAY', '10:00', '20:00'),
  (11, 2, 'SATURDAY', '08:00', '18:00'),
  (12, 2, 'SUNDAY', '09:00', '14:00'),
  (13, 3, 'MONDAY', '12:00', '20:00'),
  (14, 3, 'TUESDAY', '12:00', '20:00'),
  (15, 3, 'WEDNESDAY', '12:00', '20:00'),
  (16, 3, 'THURSDAY', '12:00', '20:00'),
  (17, 3, 'FRIDAY', '12:00', '20:00')
ON CONFLICT (id) DO NOTHING;

INSERT INTO turno (id, cliente_id, barbero_id, servicio_id, fecha, hora_inicio, hora_fin, estado, precio, observaciones, fecha_creacion) VALUES
  (1, 1, 1, 2, CURRENT_DATE - 2, '10:00', '10:45', 'COMPLETADO', 30000, 'Fade medio', NOW()),
  (2, 2, 2, 6, CURRENT_DATE - 1, '15:00', '16:00', 'COMPLETADO', 45000, NULL, NOW()),
  (3, 3, 3, 3, CURRENT_DATE - 1, '13:00', '13:45', 'NO_ASISTIO', 35000, NULL, NOW()),
  (4, 4, 1, 1, CURRENT_DATE + 1, '09:00', '09:30', 'CONFIRMADO', 25000, NULL, NOW()),
  (5, 1, 2, 5, CURRENT_DATE + 1, '11:00', '11:30', 'PENDIENTE', 28000, 'Piel sensible', NOW()),
  (6, 5, 3, 7, CURRENT_DATE + 2, '14:00', '14:15', 'PENDIENTE', 10000, 'Diseño lateral', NOW()),
  (7, 2, 1, 4, CURRENT_DATE + 3, '16:00', '16:30', 'CANCELADO', 18000, NULL, NOW())
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('barbero', 'id'), (SELECT COALESCE(MAX(id), 1) FROM barbero));
SELECT setval(pg_get_serial_sequence('servicio', 'id'), (SELECT COALESCE(MAX(id), 1) FROM servicio));
SELECT setval(pg_get_serial_sequence('cliente', 'id'), (SELECT COALESCE(MAX(id), 1) FROM cliente));
SELECT setval(pg_get_serial_sequence('horario_barbero', 'id'), (SELECT COALESCE(MAX(id), 1) FROM horario_barbero));
SELECT setval(pg_get_serial_sequence('turno', 'id'), (SELECT COALESCE(MAX(id), 1) FROM turno));
