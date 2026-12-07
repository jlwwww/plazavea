INSERT INTO producto(codigo_sku,codigo_barras,nombre,descripcion,precio,ubicacion,id_categoria)
SELECT 'DEMO-ARROZ','0000000000017','Arroz demo','Bolsa de un kilogramo',6.40,'Pasillo 2',id_categoria
FROM categoria WHERE nombre='Abarrotes';

INSERT INTO producto(codigo_sku,codigo_barras,nombre,descripcion,precio,ubicacion,id_categoria)
SELECT 'DEMO-CAFE','0000000000024','Café demo','Café molido de 250 gramos',12.90,'Pasillo 4',id_categoria
FROM categoria WHERE nombre='Abarrotes';

INSERT INTO inventario(id_producto,stock_actual,stock_minimo,fecha_actualizacion)
SELECT id_producto,12,5,CURRENT_TIMESTAMP FROM producto WHERE codigo_sku='DEMO-ARROZ';

INSERT INTO inventario(id_producto,stock_actual,stock_minimo,fecha_actualizacion)
SELECT id_producto,3,5,CURRENT_TIMESTAMP FROM producto WHERE codigo_sku='DEMO-CAFE';

INSERT INTO movimiento_inventario(id_producto,id_usuario,operacion,tipo,cantidad,motivo,stock_anterior,stock_resultante)
SELECT i.id_producto,u.id_usuario,RANDOM_UUID(),'AJUSTE',i.stock_actual,'Conteo inicial de demostración',NULL,i.stock_actual
FROM inventario i CROSS JOIN usuario u WHERE u.nombre_usuario='inventario';

INSERT INTO alerta_reposicion(id_producto,stock_registrado,minimo_configurado,estado)
SELECT id_producto,stock_actual,stock_minimo,'ABIERTA' FROM inventario WHERE stock_actual<=stock_minimo;

INSERT INTO solicitud_cliente(tipo,nombre_cliente,descripcion,estado,id_usuario,operacion)
SELECT 'RECLAMO','Cliente ficticio','Reportó que el empaque llegó dañado.','REGISTRADA',id_usuario,RANDOM_UUID()
FROM usuario WHERE nombre_usuario='servicio';

INSERT INTO seguimiento_solicitud(id_solicitud,estado,comentario,id_usuario,operacion)
SELECT id_solicitud,estado,'Se registró el reclamo de demostración.',id_usuario,operacion FROM solicitud_cliente;
