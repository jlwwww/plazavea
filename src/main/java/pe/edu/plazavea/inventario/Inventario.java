package pe.edu.plazavea.inventario;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class Inventario {
    enum Tipo { ENTRADA, SALIDA, AJUSTE }

    record Saldo(int stock, Integer minimo) {}

    private final JdbcTemplate db;

    Inventario(JdbcTemplate db) {
        this.db = db;
    }

    Map<String,Object> ficha(int id) {
        return db.queryForList("""
            SELECT p.nombre,p.codigo_sku,i.stock_actual,i.stock_minimo
            FROM producto p LEFT JOIN inventario i ON i.id_producto=p.id_producto
            WHERE p.id_producto=? AND p.activo=TRUE
            """, id).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    List<Map<String,Object>> movimientos(int id) {
        return db.queryForList("""
            SELECT m.tipo,m.cantidad,m.motivo,m.stock_anterior,m.stock_resultante,m.fecha_hora,u.nombre_usuario
            FROM movimiento_inventario m JOIN usuario u ON u.id_usuario=m.id_usuario
            WHERE m.id_producto=? ORDER BY m.id_movimiento DESC
            """, id);
    }

    List<Map<String,Object>> alertas() {
        return db.queryForList("""
            SELECT p.id_producto,p.codigo_sku,p.nombre,a.stock_registrado,a.minimo_configurado,a.fecha_generacion
            FROM alerta_reposicion a JOIN producto p ON p.id_producto=a.id_producto
            WHERE a.estado='ABIERTA' ORDER BY a.fecha_generacion,p.codigo_sku
            """);
    }

    // El producto existe incluso antes del primer conteo y serializa los cambios de ese SKU.
    Saldo bloquear(int id) {
        if (db.queryForList("SELECT id_producto FROM producto WHERE id_producto=? AND activo=TRUE FOR UPDATE", id).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return db.query("SELECT stock_actual,stock_minimo FROM inventario WHERE id_producto=? FOR UPDATE",
            (r,n) -> new Saldo(r.getInt(1),r.getObject(2,Integer.class)),id).stream().findFirst().orElse(null);
    }

    @Transactional
    public void registrar(int id, Tipo tipo, int cantidad, String motivo, UUID operacion, String usuario) {
        if (cantidad < 0 || (cantidad == 0 && tipo != Tipo.AJUSTE)) {
            throw new IllegalArgumentException("Ingresa una cantidad positiva. Para un ajuste se admite cero.");
        }
        if (motivo.isBlank() || motivo.strip().length() > 150) {
            throw new IllegalArgumentException("Escribe un motivo de hasta 150 caracteres.");
        }
        Saldo saldo = bloquear(id);
        if (!db.queryForList("SELECT id_movimiento FROM movimiento_inventario WHERE id_producto=? AND operacion=?",
                id, operacion.toString()).isEmpty()) return;
        int anterior = saldo == null ? 0 : saldo.stock();
        long siguiente = switch (tipo) {
            case ENTRADA -> (long) anterior + cantidad;
            case SALIDA -> (long) anterior - cantidad;
            case AJUSTE -> cantidad;
        };
        if (siguiente < 0) throw new IllegalArgumentException("La salida supera las existencias registradas.");
        if (siguiente > Integer.MAX_VALUE) throw new IllegalArgumentException("El saldo supera el máximo permitido.");
        if (saldo == null) {
            db.update("INSERT INTO inventario(id_producto,stock_actual,fecha_actualizacion) VALUES (?,?,CURRENT_TIMESTAMP)",id,siguiente);
        } else {
            db.update("UPDATE inventario SET stock_actual=?,fecha_actualizacion=CURRENT_TIMESTAMP WHERE id_producto=?",siguiente,id);
        }
        int usuarioId = db.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND activo=TRUE",Integer.class,usuario);
        db.update("""
            INSERT INTO movimiento_inventario(id_producto,id_usuario,operacion,tipo,cantidad,motivo,stock_anterior,stock_resultante)
            VALUES (?,?,?,?,?,?,?,?)
            """,id,usuarioId,operacion.toString(),tipo.name(),cantidad,motivo.strip(),saldo == null ? null : anterior,siguiente);
        evaluar(id,(int) siguiente,saldo == null ? null : saldo.minimo());
    }

    @Transactional
    public void configurarMinimo(int id, int minimo) {
        if (minimo < 0) throw new IllegalArgumentException("El mínimo debe ser cero o mayor.");
        Saldo saldo = bloquear(id);
        if (saldo == null) throw new IllegalArgumentException("Registra primero las existencias del producto.");
        db.update("UPDATE inventario SET stock_minimo=? WHERE id_producto=?",minimo,id);
        evaluar(id,saldo.stock(),minimo);
    }

    private void evaluar(int id, int stock, Integer minimo) {
        if (minimo == null) return;
        if (stock > minimo) {
            db.update("""
                INSERT INTO cierre_alerta(id_alerta)
                SELECT id_alerta FROM alerta_reposicion WHERE id_producto=? AND estado='ABIERTA'
                """,id);
            db.update("UPDATE alerta_reposicion SET estado='ATENDIDA' WHERE id_producto=? AND estado='ABIERTA'",id);
            return;
        }
        var abiertas = db.queryForList("SELECT id_alerta FROM alerta_reposicion WHERE id_producto=? AND estado='ABIERTA'",Long.class,id);
        if (abiertas.isEmpty()) {
            db.update("INSERT INTO alerta_reposicion(id_producto,stock_registrado,minimo_configurado,estado) VALUES (?,?,?,'ABIERTA')",
                id,stock,minimo);
        } else {
            db.update("UPDATE alerta_reposicion SET stock_registrado=?,minimo_configurado=? WHERE id_alerta=?",stock,minimo,abiertas.get(0));
        }
    }
}
