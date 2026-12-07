package pe.edu.plazavea.reportes;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;
import static pe.edu.plazavea.reportes.Reportes.Tipo.*;

@SpringBootTest(properties={"spring.datasource.url=${PLAZAVEA_TEST_MYSQL_URL:jdbc:h2:mem:reportes;MODE=MySQL;DATABASE_TO_LOWER=TRUE}",
    "APP_ADMIN_PASSWORD=clave-solo-pruebas"})
@Transactional
class ReportesTest {
    @Autowired Reportes reportes;
    @Autowired JdbcTemplate db;
    final LocalDate dia = LocalDate.of(2025,5,10);
    int producto;
    int usuario;

    @BeforeEach
    void preparar() {
        db.update("INSERT INTO producto(codigo_sku,nombre,precio,id_categoria) SELECT 'R1','Arroz',5,MIN(id_categoria) FROM categoria");
        producto = db.queryForObject("SELECT id_producto FROM producto WHERE codigo_sku='R1'",Integer.class);
        usuario = db.queryForObject("SELECT id_usuario FROM usuario WHERE nombre_usuario='admin'",Integer.class);
    }

    @Test
    void alertasQueCruzanElPeriodoSeAgrupanPorProducto() {
        db.update("""
            INSERT INTO alerta_reposicion(id_producto,stock_registrado,minimo_configurado,estado,fecha_generacion)
            VALUES (?,0,5,'ATENDIDA','2025-05-01'),(?,2,5,'ABIERTA','2025-05-10'),(?,1,5,'ATENDIDA','2025-04-01')
            """,producto,producto,producto);
        db.update("""
            INSERT INTO cierre_alerta(id_alerta,fecha_cierre)
            SELECT id_alerta,'2025-05-10 00:01:00' FROM alerta_reposicion WHERE fecha_generacion='2025-05-01'
            """);
        var filas = reportes.generar(STOCK,dia,dia);
        assertEquals(1,filas.size());
        assertEquals("2",filas.get(0).get(2));
        assertEquals("1",reportes.generar(STOCK,dia.plusDays(1),dia.plusDays(1)).get(0).get(2));
        assertTrue(reportes.generar(STOCK,dia.minusMonths(6),dia.minusMonths(5)).isEmpty());
    }

    @Test
    void discrepanciasExcluyenConteoInicialYAjustesSinDiferencia() {
        int n=0;
        for (Integer previo : new Integer[]{null,5,8}) {
            db.update("""
                INSERT INTO movimiento_inventario(id_producto,id_usuario,operacion,tipo,cantidad,motivo,stock_anterior,stock_resultante,fecha_hora)
                VALUES (?,?,?,'AJUSTE',5,'Conteo',?,5,'2025-05-10 23:59:59')
                """,producto,usuario,"ajuste"+n++,previo);
        }
        var filas=reportes.generar(DISCREPANCIAS,dia,dia);
        assertEquals(1,filas.size());
        assertEquals("-3",filas.get(0).get(5));
        assertTrue(reportes.generar(DISCREPANCIAS,dia.plusDays(1),dia.plusDays(1)).isEmpty());
    }

    @Test
    void reposicionMuestraElEstadoAlCorte() {
        db.update("""
            INSERT INTO solicitud_reposicion(id_producto,id_usuario,cantidad_solicitada,estado,operacion,fecha_solicitud)
            VALUES (?,?,8,'ATENDIDA','pedido','2025-05-10')
            """,producto,usuario);
        int id=db.queryForObject("SELECT id_reposicion FROM solicitud_reposicion WHERE operacion='pedido'",Integer.class);
        db.update("""
            INSERT INTO seguimiento_reposicion(id_reposicion,id_usuario,estado,fecha_hora)
            VALUES (?,?,'PENDIENTE','2025-05-10'),(?,?,'ATENDIDA','2025-05-11')
            """,id,usuario,id,usuario);
        assertEquals("PENDIENTE",reportes.generar(REPOSICIONES,dia,dia).get(0).get(5));
        assertEquals("ATENDIDA",reportes.generar(REPOSICIONES,dia,dia.plusDays(1)).get(0).get(5));
    }

    @Test
    void consultasSeCuentanPorPrimeraResolucion() {
        for (String tipo : List.of("CONSULTA","RECLAMO","SOLICITUD")) {
            db.update("""
                INSERT INTO solicitud_cliente(tipo,descripcion,estado,fecha_registro,id_usuario,operacion)
                VALUES (?,'Caso de prueba','CERRADA','2025-04-30',?,?)
                """,tipo,usuario,tipo);
            int id=db.queryForObject("SELECT id_solicitud FROM solicitud_cliente WHERE operacion=?",Integer.class,tipo);
            db.update("""
                INSERT INTO seguimiento_solicitud(id_solicitud,estado,id_usuario,operacion,fecha_hora)
                VALUES (?,'RESUELTA',?,'resuelto','2025-05-10'),(?,'RESUELTA',?,'nota','2025-05-11'),
                       (?,'CERRADA',?,'cierre','2025-05-12')
                """,id,usuario,id,usuario,id,usuario);
        }
        assertEquals(1,reportes.generar(CONSULTAS,dia,dia).size());
        assertTrue(reportes.generar(CONSULTAS,dia.plusDays(1),dia.plusDays(2)).isEmpty());
    }
}
