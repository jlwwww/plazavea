package pe.edu.plazavea.catalogo;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties={"spring.datasource.url=${PLAZAVEA_TEST_MYSQL_URL:jdbc:h2:mem:caja;MODE=MySQL;DATABASE_TO_LOWER=TRUE}",
    "APP_ADMIN_PASSWORD=clave-solo-pruebas"})
@Transactional
class ConsultaCajaTest {
    @Autowired JdbcTemplate db;
    @Autowired ConsultaCaja caja;
    private final LocalDate fecha = LocalDate.of(2026,12,6);
    private int id;

    @BeforeEach
    void producto() {
        db.update("""
            INSERT INTO producto(codigo_sku,codigo_barras,nombre,descripcion,precio,id_categoria)
            SELECT 'CA-1','00123','Café','Molido',12.50,MIN(id_categoria) FROM categoria
            """);
        id = db.queryForObject("SELECT id_producto FROM producto WHERE codigo_sku='CA-1'",Integer.class);
    }

    void promocion(String precio, int inicio, int fin) {
        db.update("INSERT INTO promocion(id_producto,descripcion,precio_promocional,fecha_inicio,fecha_fin) VALUES (?,'Oferta',?,?,?)",
            id,new BigDecimal(precio),fecha.plusDays(inicio),fecha.plusDays(fin));
    }

    @Test
    void codigoExactoYSoloProductosActivos() {
        assertEquals(1,caja.porCodigo("00123").size());
        assertEquals(1,caja.porCodigo("ca-1").size());
        assertTrue(caja.porCodigo("123").isEmpty());
        db.update("UPDATE producto SET activo=FALSE WHERE id_producto=?",id);
        assertTrue(caja.porCodigo("00123").isEmpty());
        assertTrue(caja.verificar(id,fecha).isEmpty());
    }

    @Test
    void respetaAmbosExtremosDeVigencia() {
        promocion("9.00",-5,-1);
        promocion("8.00",1,4);
        var regular = caja.verificar(id,fecha).orElseThrow();
        assertTrue(regular.promociones().isEmpty());
        assertEquals(new BigDecimal("12.50"),regular.precioAplicable());
        promocion("10.00",-2,0);
        promocion("10.00",0,3);
        var oferta = caja.verificar(id,fecha).orElseThrow();
        assertEquals(2,oferta.promociones().size());
        assertEquals(new BigDecimal("10.00"),oferta.precioAplicable());
        assertEquals("Molido",oferta.descripcion());
    }

    @Test
    void senalaIncidenciasSinConfirmarPrecio() {
        promocion("15.00",0,0);
        assertNull(caja.verificar(id,fecha).orElseThrow().precioAplicable());
        promocion("10.00",0,0);
        var conflicto = caja.verificar(id,fecha).orElseThrow();
        assertNull(conflicto.precioAplicable());
        assertTrue(conflicto.incidencia().contains("distintos"));
        db.update("INSERT INTO revision_precio VALUES (?,?)",id,"Revisar etiqueta de góndola");
        var revision = caja.verificar(id,fecha).orElseThrow();
        assertEquals("Revisar etiqueta de góndola",revision.incidencia());
        assertNull(revision.precioAplicable());
    }
}
