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
class Reposiciones {
    enum Estado {
        PENDIENTE, EN_PROCESO, ATENDIDA, CANCELADA;

        List<Estado> siguientes() {
            return switch (this) {
                case PENDIENTE -> List.of(EN_PROCESO, CANCELADA);
                case EN_PROCESO -> List.of(ATENDIDA, CANCELADA);
                default -> List.of();
            };
        }
    }

    record Registro(int id, boolean nueva) {}

    private final JdbcTemplate db;
    private final Inventario inventario;

    Reposiciones(JdbcTemplate db, Inventario inventario) {
        this.db = db;
        this.inventario = inventario;
    }

    Integer abierta(int producto) {
        return db.queryForList("""
            SELECT id_reposicion FROM solicitud_reposicion
            WHERE id_producto=? AND estado IN ('PENDIENTE','EN_PROCESO')
            """, Integer.class, producto).stream().findFirst().orElse(null);
    }

    @Transactional
    public Registro registrar(int producto, int cantidad, String observaciones, UUID operacion, String usuario) {
        var saldo = inventario.bloquear(producto);
        var previa = db.queryForList("SELECT id_reposicion FROM solicitud_reposicion WHERE id_producto=? AND operacion=?",
            Integer.class, producto, operacion.toString());
        if (!previa.isEmpty()) return new Registro(previa.get(0), false);
        Integer existente = abierta(producto);
        if (existente != null) return new Registro(existente, false);
        if (saldo == null || (saldo.stock() > 0 && (saldo.minimo() == null || saldo.stock() > saldo.minimo()))) {
            throw new IllegalArgumentException("Solo se puede solicitar reposición con stock agotado o al nivel mínimo configurado o por debajo.");
        }
        if (cantidad < 1) throw new IllegalArgumentException("La cantidad solicitada debe ser mayor que cero.");
        if (observaciones.length() > 255) throw new IllegalArgumentException("Las observaciones admiten hasta 255 caracteres.");
        int autor = usuarioId(usuario);
        db.update("""
            INSERT INTO solicitud_reposicion(id_producto,id_alerta,id_usuario,cantidad_solicitada,observaciones,estado,operacion)
            VALUES (?,(SELECT id_alerta FROM alerta_reposicion WHERE id_producto=? AND estado='ABIERTA'),?,?,?,'PENDIENTE',?)
            """,producto,producto,autor,cantidad,observaciones.strip(),operacion.toString());
        int id = db.queryForObject("SELECT id_reposicion FROM solicitud_reposicion WHERE id_producto=? AND operacion=?",
            Integer.class, producto, operacion.toString());
        anotar(id, Estado.PENDIENTE, autor);
        return new Registro(id, true);
    }

    @Transactional
    public void cambiar(int id, Estado anterior, Estado destino, String usuario) {
        if (!anterior.siguientes().contains(destino)) throw new IllegalArgumentException("Ese cambio de estado no está permitido.");
        int cambios = db.update("UPDATE solicitud_reposicion SET estado=? WHERE id_reposicion=? AND estado=?",
            destino.name(),id,anterior.name());
        if (cambios == 0) throw new IllegalArgumentException("El estado ya cambió. Revisa el historial actualizado.");
        anotar(id,destino,usuarioId(usuario));
    }

    private int usuarioId(String usuario) {
        return db.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND activo=TRUE", Integer.class, usuario);
    }

    private void anotar(int id, Estado estado, int usuario) {
        db.update("INSERT INTO seguimiento_reposicion(id_reposicion,estado,id_usuario) VALUES (?,?,?)", id,estado.name(),usuario);
    }

    private static final String CONSULTA = """
        SELECT s.*,p.codigo_sku,p.nombre,u.nombre_usuario FROM solicitud_reposicion s
        JOIN producto p ON p.id_producto=s.id_producto JOIN usuario u ON u.id_usuario=s.id_usuario
        """;

    List<Map<String,Object>> listar() {
        return db.queryForList(CONSULTA + " ORDER BY s.id_reposicion DESC");
    }

    Map<String,Object> detalle(int id) {
        return db.queryForList(CONSULTA + " WHERE s.id_reposicion=?",id).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    List<Map<String,Object>> historial(int id) {
        return db.queryForList("""
            SELECT h.estado,h.fecha_hora,u.nombre_usuario FROM seguimiento_reposicion h
            JOIN usuario u ON u.id_usuario=h.id_usuario WHERE h.id_reposicion=? ORDER BY h.id_seguimiento
            """,id);
    }
}
