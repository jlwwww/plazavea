package pe.edu.plazavea.catalogo;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.*;

@Repository
class CatalogoDao {
    private final JdbcTemplate db;
    CatalogoDao(JdbcTemplate db) { this.db = db; }

    List<Map<String,Object>> categorias() {
        return db.queryForList("SELECT id_categoria, nombre FROM categoria ORDER BY nombre");
    }

    int insertar(AltaProducto p) {
        return db.update("""
            INSERT INTO producto(codigo_sku,codigo_barras,nombre,id_categoria,descripcion,precio,ubicacion)
            SELECT ?,?,?,id_categoria,?,?,? FROM categoria WHERE id_categoria=?
            """,p.sku().strip().toUpperCase(Locale.ROOT), p.barras().strip(), p.nombre().strip(),
            p.descripcion().strip(), p.precio(), p.ubicacion().strip(), p.categoria());
    }

    List<Map<String,Object>> buscar(String q) {
        String patron = "%" + q.replace("!", "!!").replace("%", "!%").replace("_", "!_").toLowerCase(Locale.ROOT) + "%";
        return db.queryForList("""
            SELECT p.id_producto,p.codigo_sku,p.nombre,c.nombre AS categoria,p.precio
            FROM producto p JOIN categoria c ON c.id_categoria=p.id_categoria
            WHERE p.activo=TRUE AND (LOWER(p.codigo_sku)=LOWER(?) OR p.codigo_barras=?
            OR LOWER(p.nombre) LIKE ? ESCAPE '!' OR LOWER(c.nombre) LIKE ? ESCAPE '!')
            ORDER BY p.nombre,p.codigo_sku
            """,q,q,patron,patron);
    }

    Optional<Map<String,Object>> detalle(int id) {
        return db.queryForList("""
            SELECT p.*,c.nombre AS categoria,i.stock_actual,i.fecha_actualizacion FROM producto p
            JOIN categoria c ON c.id_categoria=p.id_categoria
            LEFT JOIN inventario i ON i.id_producto=p.id_producto
            WHERE p.id_producto=? AND p.activo=TRUE
            """,id).stream().findFirst();
    }
}
