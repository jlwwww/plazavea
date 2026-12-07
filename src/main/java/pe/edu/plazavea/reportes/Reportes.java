package pe.edu.plazavea.reportes;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class Reportes {
    enum Tipo {
        STOCK("Productos con bajo stock", "INVENTARIO", "Productos", List.of("SKU","Producto","Alertas en el período","Stock actual","Mínimo actual"), """
            SELECT p.codigo_sku,p.nombre,COUNT(*),i.stock_actual,i.stock_minimo
            FROM alerta_reposicion a JOIN producto p ON p.id_producto=a.id_producto
            LEFT JOIN inventario i ON i.id_producto=p.id_producto
            LEFT JOIN cierre_alerta c ON c.id_alerta=a.id_alerta
            WHERE DATE(a.fecha_generacion)<=:hasta
              AND COALESCE(DATE(c.fecha_cierre),
                  CASE WHEN a.estado='ABIERTA' THEN CURRENT_DATE ELSE DATE(a.fecha_generacion) END)>=:desde
            GROUP BY p.id_producto,p.codigo_sku,p.nombre,i.stock_actual,i.stock_minimo
            ORDER BY p.nombre,p.codigo_sku
            """),
        DISCREPANCIAS("Discrepancias de inventario", "INVENTARIO", "Ajustes con diferencia",
            List.of("Fecha de ajuste","SKU","Producto","Saldo previo","Conteo físico","Diferencia","Motivo"), """
            SELECT m.fecha_hora,p.codigo_sku,p.nombre,m.stock_anterior,m.stock_resultante,
                   m.stock_resultante-m.stock_anterior,m.motivo
            FROM movimiento_inventario m JOIN producto p ON p.id_producto=m.id_producto
            WHERE m.tipo='AJUSTE' AND m.stock_resultante<>m.stock_anterior
              AND DATE(m.fecha_hora) BETWEEN :desde AND :hasta
            ORDER BY m.fecha_hora DESC,m.id_movimiento DESC
            """),
        REPOSICIONES("Reposiciones", "INVENTARIO", "Solicitudes", List.of("Solicitud","Fecha de registro","SKU","Producto","Unidades","Estado al fin del período"), """
            SELECT s.id_reposicion,s.fecha_solicitud,p.codigo_sku,p.nombre,s.cantidad_solicitada,
                   (SELECT h.estado FROM seguimiento_reposicion h WHERE h.id_reposicion=s.id_reposicion
                    AND DATE(h.fecha_hora)<=:hasta ORDER BY h.fecha_hora DESC,h.id_seguimiento DESC LIMIT 1)
            FROM solicitud_reposicion s JOIN producto p ON p.id_producto=s.id_producto
            WHERE DATE(s.fecha_solicitud) BETWEEN :desde AND :hasta
            ORDER BY s.fecha_solicitud DESC,s.id_reposicion DESC
            """),
        CONSULTAS("Consultas atendidas", "SERVICIO", "Consultas resueltas", List.of("Caso","Fecha de registro","Fecha de resolución","Atendida por"), """
            SELECT s.id_solicitud,s.fecha_registro,h.fecha_hora,u.nombre_usuario
            FROM solicitud_cliente s JOIN seguimiento_solicitud h ON h.id_seguimiento=(
                SELECT MIN(r.id_seguimiento) FROM seguimiento_solicitud r
                WHERE r.id_solicitud=s.id_solicitud AND r.estado='RESUELTA')
            JOIN usuario u ON u.id_usuario=h.id_usuario
            WHERE s.tipo='CONSULTA' AND DATE(h.fecha_hora) BETWEEN :desde AND :hasta
            ORDER BY h.fecha_hora DESC,s.id_solicitud DESC
            """);

        public final String titulo;
        final String rol;
        public final String unidad;
        public final List<String> columnas;
        final String consulta;

        Tipo(String titulo, String rol, String unidad, List<String> columnas, String consulta) {
            this.titulo = titulo;
            this.rol = rol;
            this.unidad = unidad;
            this.columnas = columnas;
            this.consulta = consulta;
        }
    }

    private final NamedParameterJdbcTemplate db;
    Reportes(NamedParameterJdbcTemplate db) { this.db = db; }

    List<List<String>> generar(Tipo tipo, LocalDate desde, LocalDate hasta) {
        return db.query(tipo.consulta,Map.of("desde",desde,"hasta",hasta),(rs,n) -> {
            var fila = new ArrayList<String>(tipo.columnas.size());
            for (int i=1; i<=tipo.columnas.size(); i++) {
                String valor = rs.getString(i);
                fila.add(valor == null ? "Sin registro" : valor);
            }
            return fila;
        });
    }
}
