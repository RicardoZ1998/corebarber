-- Productos de barbería masculina. Idempotente en cada arranque.

INSERT INTO producto (id, nombre, marca, categoria, descripcion, precio, stock, stock_minimo, activo) VALUES
  (1, 'Pomada mate fijación fuerte', 'Reuzel', 'CABELLO', 'Acabado mate, base agua, 113 g', 65000, 18, 5, true),
  (2, 'Cera brillante fijación media', 'Layrite', 'CABELLO', 'Acabado brillante, fácil de lavar', 58000, 12, 5, true),
  (3, 'Polvo texturizador', 'Slick Gorilla', 'CABELLO', 'Volumen y textura instantánea', 52000, 4, 5, true),
  (4, 'Aceite para barba', 'Beardbrand', 'BARBA', 'Aceite hidratante con aroma a sándalo, 30 ml', 48000, 20, 6, true),
  (5, 'Bálsamo para barba', 'Honest Amish', 'BARBA', 'Suaviza y da forma a la barba', 45000, 9, 4, true),
  (6, 'Shampoo para barba', 'Proraso', 'BARBA', 'Limpieza suave para barba y bigote', 38000, 15, 5, true),
  (7, 'Crema de afeitar', 'Proraso', 'AFEITADO', 'Eucalipto y mentol, 150 ml', 32000, 10, 4, true),
  (8, 'After shave bálsamo', 'Nivea Men', 'AFEITADO', 'Calma la irritación después del afeitado', 28000, 3, 4, true),
  (9, 'Peine de madera', 'CoreBarber', 'HERRAMIENTAS', 'Peine antiestático para barba', 15000, 25, 5, true)
ON CONFLICT (id) DO NOTHING;

INSERT INTO movimiento_inventario (id, producto_id, tipo, cantidad, precio_unitario, fecha, motivo, turno_id) VALUES
  (1, 1, 'ENTRADA', 20, 65000, NOW() - INTERVAL '10 days', 'Stock inicial', NULL),
  (2, 4, 'ENTRADA', 21, 48000, NOW() - INTERVAL '10 days', 'Stock inicial', NULL),
  (3, 1, 'SALIDA', 2, 65000, NOW() - INTERVAL '2 days', 'Venta en turno #1', 1),
  (4, 4, 'SALIDA', 1, 48000, NOW() - INTERVAL '1 day', 'Venta en turno #2', 2)
ON CONFLICT (id) DO NOTHING;

SELECT setval(pg_get_serial_sequence('producto', 'id'), (SELECT COALESCE(MAX(id), 1) FROM producto));
SELECT setval(pg_get_serial_sequence('movimiento_inventario', 'id'), (SELECT COALESCE(MAX(id), 1) FROM movimiento_inventario));
