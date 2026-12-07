package pe.edu.plazavea.atencion;

import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class Casos {
    enum Tipo { CONSULTA, SOLICITUD, RECLAMO }

    enum Estado {
        REGISTRADA, EN_PROCESO, RESUELTA, CERRADA;

        List<Estado> opciones() {
            return switch (this) {
                case REGISTRADA -> List.of(this, EN_PROCESO);
                case EN_PROCESO -> List.of(this, RESUELTA);
                case RESUELTA -> List.of(this, CERRADA);
                case CERRADA -> List.of();
            };
        }
    }

    public record Alta(@NotNull Tipo tipo, @Size(max=100) String nombre, @Size(max=60) String contacto,
            @NotBlank @Size(max=500) String descripcion, @NotNull UUID operacion) {}

    public record Ficha(Map<String,Object> caso, List<Map<String,Object>> historial, List<Estado> opciones) {}

    private final JdbcTemplate db;
    Casos(JdbcTemplate db) { this.db = db; }

    @Transactional
    public int registrar(Alta alta, String usuario) {
        int autor = db.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND activo=TRUE FOR UPDATE",
            Integer.class,usuario);
        String token = alta.operacion().toString();
        String buscar = "SELECT id_solicitud FROM solicitud_cliente WHERE id_usuario=? AND operacion=?";
        var previa = db.queryForList(buscar,Integer.class,autor,token);
        if (!previa.isEmpty()) return previa.get(0);
        db.update("""
            INSERT INTO solicitud_cliente(tipo,nombre_cliente,contacto_cliente,descripcion,estado,id_usuario,operacion)
            VALUES (?,?,?,?,'REGISTRADA',?,?)
            """,alta.tipo().name(),opcional(alta.nombre()),opcional(alta.contacto()),alta.descripcion().strip(),autor,token);
        int id = db.queryForObject(buscar,Integer.class,autor,token);
        anotar(id,Estado.REGISTRADA,null,autor,token);
        return id;
    }

    private static String opcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    List<Map<String,Object>> buscar(Integer id) {
        String columnas = "SELECT id_solicitud,tipo,estado,fecha_registro FROM solicitud_cliente ";
        if (id == null) return db.queryForList(columnas + "ORDER BY id_solicitud DESC LIMIT 50");
        return db.queryForList(columnas + "WHERE id_solicitud=?",id);
    }

    @Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
    public Ficha ficha(int id) {
        var caso = db.queryForList("""
            SELECT s.*,u.nombre_usuario FROM solicitud_cliente s JOIN usuario u ON u.id_usuario=s.id_usuario
            WHERE s.id_solicitud=?
            """,id).stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        var historial = db.queryForList("""
            SELECT h.estado,h.comentario,h.fecha_hora,u.nombre_usuario FROM seguimiento_solicitud h
            JOIN usuario u ON u.id_usuario=h.id_usuario WHERE h.id_solicitud=? ORDER BY h.id_seguimiento
            """,id);
        return new Ficha(caso,historial,Estado.valueOf((String)caso.get("estado")).opciones());
    }

    @Transactional
    public void actualizar(int id, Estado anterior, Estado destino, String comentario, UUID operacion, String usuario) {
        String estado = db.queryForList("SELECT estado FROM solicitud_cliente WHERE id_solicitud=? FOR UPDATE",String.class,id)
            .stream().findFirst().orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        int autor = db.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario=? AND activo=TRUE",Integer.class,usuario);
        String token = operacion.toString();
        if (!db.queryForList("SELECT id_seguimiento FROM seguimiento_solicitud WHERE id_solicitud=? AND id_usuario=? AND operacion=?",
                id,autor,token).isEmpty()) return;
        if (!anterior.name().equals(estado)) throw new IllegalArgumentException("Otro usuario cambió el estado. Revisa el historial actualizado.");
        if (!anterior.opciones().contains(destino)) throw new IllegalArgumentException("El estado actual no permite ese cambio.");
        String nota = opcional(comentario);
        if (nota == null && destino == anterior) throw new IllegalArgumentException("Escribe una observación para agregarla al historial.");
        if (nota != null && nota.length() > 255) throw new IllegalArgumentException("La observación admite hasta 255 caracteres.");
        if (anterior != destino) db.update("UPDATE solicitud_cliente SET estado=? WHERE id_solicitud=?",destino.name(),id);
        anotar(id,destino,nota,autor,token);
    }

    private void anotar(int id, Estado estado, String nota, int autor, String token) {
        db.update("INSERT INTO seguimiento_solicitud(id_solicitud,estado,comentario,id_usuario,operacion) VALUES (?,?,?,?,?)",
            id,estado.name(),nota,autor,token);
    }
}
