package pe.edu.plazavea.catalogo;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class ConsultaCaja {
    public record Promocion(String descripcion, BigDecimal precio, LocalDate inicio, LocalDate fin) {}
    public record Ficha(String sku, String nombre, String descripcion, BigDecimal precioRegistrado,
            List<Promocion> promociones, BigDecimal precioAplicable, String incidencia) {}

    private final JdbcTemplate db;

    ConsultaCaja(JdbcTemplate db) { this.db = db; }

    List<Map<String,Object>> porCodigo(String codigo) {
        return db.queryForList("""
            SELECT id_producto,codigo_sku,nombre FROM producto
            WHERE activo=TRUE AND (codigo_barras=? OR LOWER(codigo_sku)=LOWER(?))
            ORDER BY codigo_sku
            """,codigo,codigo);
    }

    Optional<Ficha> verificar(int id, LocalDate fecha) {
        return db.query("""
            SELECT p.codigo_sku,p.nombre,p.descripcion,p.precio,r.motivo,
                   m.id_promocion,m.descripcion AS oferta,m.precio_promocional,m.fecha_inicio,m.fecha_fin
            FROM producto p LEFT JOIN revision_precio r ON r.id_producto=p.id_producto
            LEFT JOIN promocion m ON m.id_producto=p.id_producto AND ? BETWEEN m.fecha_inicio AND m.fecha_fin
            WHERE p.id_producto=? AND p.activo=TRUE ORDER BY m.id_promocion
            """, rs -> {
                if (!rs.next()) return Optional.<Ficha>empty();
                String sku = rs.getString("codigo_sku");
                String nombre = rs.getString("nombre");
                String descripcion = rs.getString("descripcion");
                BigDecimal base = rs.getBigDecimal("precio");
                String incidencia = rs.getString("motivo");
                if (base == null) incidencia = "Precio registrado no disponible.";
                var ofertas = new java.util.ArrayList<Promocion>();
                do {
                    if (rs.getObject("id_promocion") != null) {
                        ofertas.add(new Promocion(rs.getString("oferta"),rs.getBigDecimal("precio_promocional"),
                            rs.getObject("fecha_inicio",LocalDate.class),rs.getObject("fecha_fin",LocalDate.class)));
                    }
                } while (rs.next());
                BigDecimal aplicable = ofertas.isEmpty() ? base : ofertas.get(0).precio();
                if (incidencia == null && ofertas.stream().anyMatch(o -> o.precio().compareTo(aplicable) != 0)) {
                    incidencia = "Las promociones vigentes indican precios distintos.";
                }
                if (incidencia == null && aplicable.compareTo(base) > 0) {
                    incidencia = "El precio promocional supera el precio registrado.";
                }
                return Optional.of(new Ficha(sku,nombre,descripcion,base,List.copyOf(ofertas),
                    incidencia == null ? aplicable : null,incidencia));
            },fecha,id);
    }
}
