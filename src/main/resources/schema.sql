CREATE TABLE IF NOT EXISTS rol (
 id_rol INT AUTO_INCREMENT PRIMARY KEY,
 nombre VARCHAR(40) NOT NULL UNIQUE
);
CREATE TABLE IF NOT EXISTS usuario (
 id_usuario INT AUTO_INCREMENT PRIMARY KEY,
 nombres VARCHAR(80) NOT NULL,
 apellidos VARCHAR(80) NOT NULL,
 nombre_usuario VARCHAR(40) NOT NULL UNIQUE,
 contrasena_hash VARCHAR(255) NOT NULL,
 activo BOOLEAN NOT NULL,
 id_rol INT NOT NULL,
 FOREIGN KEY (id_rol) REFERENCES rol(id_rol)
);
CREATE TABLE IF NOT EXISTS categoria (
 id_categoria INT AUTO_INCREMENT PRIMARY KEY,
 nombre VARCHAR(60) NOT NULL UNIQUE,
 descripcion VARCHAR(150)
);
CREATE TABLE IF NOT EXISTS producto (
 id_producto INT AUTO_INCREMENT PRIMARY KEY,
 codigo_sku VARCHAR(30) NOT NULL UNIQUE,
 codigo_barras VARCHAR(20),
 nombre VARCHAR(100) NOT NULL,
 descripcion VARCHAR(255),
 precio DECIMAL(10,2) NOT NULL CHECK (precio >= 0),
 ubicacion VARCHAR(60),
 activo BOOLEAN NOT NULL DEFAULT TRUE,
 id_categoria INT NOT NULL,
 FOREIGN KEY (id_categoria) REFERENCES categoria(id_categoria)
);
CREATE TABLE IF NOT EXISTS inventario (
 id_inventario INT AUTO_INCREMENT PRIMARY KEY,
 stock_actual INT NOT NULL CHECK (stock_actual >= 0),
 stock_minimo INT CHECK (stock_minimo >= 0),
 fecha_actualizacion DATETIME NOT NULL,
 id_producto INT NOT NULL UNIQUE,
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
);
CREATE TABLE IF NOT EXISTS movimiento_inventario (
 id_movimiento BIGINT AUTO_INCREMENT PRIMARY KEY,
 id_producto INT NOT NULL,
 id_usuario INT NOT NULL,
 operacion CHAR(36) NOT NULL,
 tipo VARCHAR(10) NOT NULL,
 cantidad INT NOT NULL CHECK (cantidad >= 0),
 motivo VARCHAR(150) NOT NULL,
 stock_anterior INT,
 stock_resultante INT NOT NULL CHECK (stock_resultante >= 0),
 fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE (id_producto, operacion),
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
 FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
);
CREATE TABLE IF NOT EXISTS alerta_reposicion (
 id_alerta BIGINT AUTO_INCREMENT PRIMARY KEY,
 id_producto INT NOT NULL,
 stock_registrado INT NOT NULL,
 minimo_configurado INT NOT NULL,
 estado VARCHAR(10) NOT NULL,
 fecha_generacion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
);
CREATE TABLE IF NOT EXISTS cierre_alerta (
 id_alerta BIGINT PRIMARY KEY,
 fecha_cierre DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (id_alerta) REFERENCES alerta_reposicion(id_alerta)
);
CREATE TABLE IF NOT EXISTS solicitud_reposicion (
 id_reposicion INT AUTO_INCREMENT PRIMARY KEY,
 id_producto INT NOT NULL,
 id_alerta BIGINT,
 id_usuario INT NOT NULL,
 cantidad_solicitada INT NOT NULL CHECK (cantidad_solicitada > 0),
 observaciones VARCHAR(255),
 estado VARCHAR(15) NOT NULL,
 operacion CHAR(36) NOT NULL,
 fecha_solicitud DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 UNIQUE (id_producto, operacion),
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
 FOREIGN KEY (id_alerta) REFERENCES alerta_reposicion(id_alerta),
 FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
);
CREATE TABLE IF NOT EXISTS seguimiento_reposicion (
 id_seguimiento BIGINT AUTO_INCREMENT PRIMARY KEY,
 id_reposicion INT NOT NULL,
 id_usuario INT NOT NULL,
 estado VARCHAR(15) NOT NULL,
 fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 FOREIGN KEY (id_reposicion) REFERENCES solicitud_reposicion(id_reposicion),
 FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
);
CREATE TABLE IF NOT EXISTS promocion (
 id_promocion INT AUTO_INCREMENT PRIMARY KEY,
 id_producto INT NOT NULL,
 descripcion VARCHAR(150) NOT NULL,
 precio_promocional DECIMAL(10,2) NOT NULL CHECK (precio_promocional >= 0),
 fecha_inicio DATE NOT NULL,
 fecha_fin DATE NOT NULL,
 CHECK (fecha_fin >= fecha_inicio),
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
);
CREATE TABLE IF NOT EXISTS revision_precio (
 id_producto INT PRIMARY KEY,
 motivo VARCHAR(150) NOT NULL,
 FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
);
CREATE TABLE IF NOT EXISTS solicitud_cliente (
 id_solicitud INT AUTO_INCREMENT PRIMARY KEY,
 tipo VARCHAR(10) NOT NULL,
 nombre_cliente VARCHAR(100),
 contacto_cliente VARCHAR(60),
 descripcion VARCHAR(500) NOT NULL,
 estado VARCHAR(15) NOT NULL,
 fecha_registro DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 id_usuario INT NOT NULL,
 operacion CHAR(36) NOT NULL,
 UNIQUE (id_usuario, operacion),
 FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
);
CREATE TABLE IF NOT EXISTS seguimiento_solicitud (
 id_seguimiento BIGINT AUTO_INCREMENT PRIMARY KEY,
 id_solicitud INT NOT NULL,
 estado VARCHAR(15) NOT NULL,
 comentario VARCHAR(255),
 fecha_hora DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
 id_usuario INT NOT NULL,
 operacion CHAR(36) NOT NULL,
 UNIQUE (id_solicitud, id_usuario, operacion),
 FOREIGN KEY (id_solicitud) REFERENCES solicitud_cliente(id_solicitud),
 FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
);
