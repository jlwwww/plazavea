package pe.edu.plazavea.inventario;

import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static pe.edu.plazavea.inventario.Inventario.Tipo.*;

@SpringBootTest(properties={
    "spring.datasource.url=${PLAZAVEA_TEST_MYSQL_URL:jdbc:h2:mem:inventario;MODE=MySQL;DATABASE_TO_LOWER=TRUE}",
    "APP_ADMIN_PASSWORD=clave-solo-pruebas"
})
class InventarioTest {
    @Autowired Inventario servicio;
    @Autowired Reposiciones reposiciones;
    @Autowired JdbcTemplate db;
    int id;

    @BeforeEach
    void producto() {
        String sku = UUID.randomUUID().toString().substring(0,20);
        db.update("INSERT INTO producto(codigo_sku,nombre,precio,id_categoria) SELECT ?,'Producto',5,MIN(id_categoria) FROM categoria",sku);
        id = db.queryForObject("SELECT id_producto FROM producto WHERE codigo_sku=?",Integer.class,sku);
    }

    void registrar(Inventario.Tipo tipo, int cantidad) {
        servicio.registrar(id,tipo,cantidad,"Conteo de prueba",UUID.randomUUID(),"admin");
    }

    int abiertas() {
        return db.queryForObject("SELECT COUNT(*) FROM alerta_reposicion WHERE id_producto=? AND estado='ABIERTA'",Integer.class,id);
    }

    @Test
    void reposicionValidaExistenciasYConservaLaTrazabilidad() {
        var token = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> reposiciones.registrar(id,4,"",token,"admin"));
        registrar(ENTRADA,4);
        servicio.configurarMinimo(id,2);
        assertThrows(IllegalArgumentException.class, () -> reposiciones.registrar(id,4,"",token,"admin"));
        registrar(SALIDA,2);
        assertThrows(IllegalArgumentException.class, () -> reposiciones.registrar(id,0,"",token,"admin"));
        var pedido = reposiciones.registrar(id,4,"Para mañana",token,"admin");
        assertTrue(pedido.nueva());
        int solicitud = pedido.id();
        assertNotNull(reposiciones.detalle(solicitud).get("id_alerta"));
        assertEquals("PENDIENTE",reposiciones.detalle(solicitud).get("estado"));
        var pendiente = Reposiciones.Estado.PENDIENTE;
        var proceso = Reposiciones.Estado.EN_PROCESO;
        var atendida = Reposiciones.Estado.ATENDIDA;
        assertThrows(IllegalArgumentException.class, () -> reposiciones.cambiar(solicitud,pendiente,atendida,"admin"));
        reposiciones.cambiar(solicitud,pendiente,proceso,"admin");
        assertThrows(IllegalArgumentException.class, () -> reposiciones.cambiar(solicitud,pendiente,Reposiciones.Estado.CANCELADA,"admin"));
        reposiciones.cambiar(solicitud,proceso,atendida,"admin");
        assertEquals(3,reposiciones.historial(solicitud).size());
        assertEquals("ATENDIDA",reposiciones.detalle(solicitud).get("estado"));
        assertNull(reposiciones.abierta(id));
        assertFalse(reposiciones.registrar(id,4,"Para mañana",token,"admin").nueva());
        assertEquals(2,servicio.ficha(id).get("stock_actual"));
    }

    @Test
    void dosSolicitudesSimultaneasParaUnProductoAgotadoCompartenCodigo() throws Exception {
        registrar(AJUSTE,0);
        var inicio = new CountDownLatch(1);
        var hilos = Executors.newFixedThreadPool(2);
        Callable<Reposiciones.Registro> registrarPedido = () -> {
            inicio.await();
            return reposiciones.registrar(id,8,"",UUID.randomUUID(),"admin");
        };
        try {
            var primera = hilos.submit(registrarPedido);
            var segunda = hilos.submit(registrarPedido);
            inicio.countDown();
            var a = primera.get(10,TimeUnit.SECONDS);
            var b = segunda.get(10,TimeUnit.SECONDS);
            assertEquals(a.id(),b.id());
            assertNotEquals(a.nueva(),b.nueva());
            assertNull(reposiciones.detalle(a.id()).get("id_alerta"));
            reposiciones.cambiar(a.id(),Reposiciones.Estado.PENDIENTE,Reposiciones.Estado.CANCELADA,"admin");
            assertEquals(2,reposiciones.historial(a.id()).size());
            assertTrue(reposiciones.registrar(id,3,"",UUID.randomUUID(),"admin").nueva());
        } finally {
            hilos.shutdownNow();
        }
    }

    @Test
    void evaluaElMinimoYConservaElHistorial() {
        registrar(ENTRADA,8);
        assertEquals(0,abiertas());
        servicio.configurarMinimo(id,5);
        registrar(SALIDA,3);
        assertEquals(1,abiertas());
        registrar(AJUSTE,0);
        assertEquals(1,abiertas());
        assertEquals(0, db.queryForObject("SELECT stock_registrado FROM alerta_reposicion WHERE id_producto=?",Integer.class,id));
        registrar(ENTRADA,9);
        assertEquals(0,abiertas());
        servicio.configurarMinimo(id,10);
        assertEquals(1,abiertas());
        assertEquals(4,servicio.movimientos(id).size());
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM alerta_reposicion WHERE id_producto=?",Integer.class,id));
    }

    @Test
    void rechazaMovimientosInvalidosYRevierteFallos() {
        assertThrows(IllegalArgumentException.class,()->registrar(SALIDA,1));
        assertThrows(IllegalArgumentException.class,()->registrar(ENTRADA,0));
        assertThrows(IllegalArgumentException.class,()->registrar(AJUSTE,-1));
        assertNull(servicio.ficha(id).get("stock_actual"));
        assertThrows(org.springframework.dao.EmptyResultDataAccessException.class,()->
            servicio.registrar(id,ENTRADA,4,"Inicial",UUID.randomUUID(),"inexistente"));
        assertNull(servicio.ficha(id).get("stock_actual"));
        registrar(ENTRADA,Integer.MAX_VALUE);
        assertThrows(IllegalArgumentException.class,()->registrar(ENTRADA,1));
        assertEquals(1,servicio.movimientos(id).size());
    }

    @Test
    void reenvioYSalidasSimultaneasConservanElSaldo() throws Exception {
        UUID operacion = UUID.randomUUID();
        for (int intento=0; intento<2; intento++) servicio.registrar(id,ENTRADA,8,"Inicial",operacion,"admin");
        assertEquals(1,servicio.movimientos(id).size());
        var inicio = new CountDownLatch(1);
        var hilos = Executors.newFixedThreadPool(2);
        Callable<Boolean> salida = () -> {
            inicio.await();
            try { registrar(SALIDA,6); return true; }
            catch (IllegalArgumentException e) { return false; }
        };
        try {
            var primera = hilos.submit(salida);
            var segunda = hilos.submit(salida);
            inicio.countDown();
            assertNotEquals(primera.get(10,TimeUnit.SECONDS),segunda.get(10,TimeUnit.SECONDS));
            assertEquals(2,servicio.ficha(id).get("stock_actual"));
            assertEquals(2,servicio.movimientos(id).size());
        } finally {
            hilos.shutdownNow();
        }
    }
}
