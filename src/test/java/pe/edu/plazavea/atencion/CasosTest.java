package pe.edu.plazavea.atencion;

import java.util.UUID;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static pe.edu.plazavea.atencion.Casos.Estado.*;

@SpringBootTest(properties={"spring.datasource.url=${PLAZAVEA_TEST_MYSQL_URL:jdbc:h2:mem:atencion;MODE=MySQL;DATABASE_TO_LOWER=TRUE}",
    "APP_ADMIN_PASSWORD=clave-solo-pruebas"})
class CasosTest {
    @Autowired Casos casos;

    Casos.Alta alta(Casos.Tipo tipo) {
        return new Casos.Alta(tipo,"  ","","Descripción de prueba",UUID.randomUUID());
    }

    @Test
    void losTresTiposConservanElPrimerSeguimiento() {
        for (var tipo : Casos.Tipo.values()) {
            var alta = alta(tipo);
            int id = casos.registrar(alta,"admin");
            assertEquals(id,casos.registrar(alta,"admin"));
            var ficha = casos.ficha(id);
            assertEquals(1,casos.buscar(id).size());
            assertNull(ficha.caso().get("nombre_cliente"));
            assertEquals(tipo.name(),ficha.caso().get("tipo"));
            assertEquals(1,ficha.historial().size());
            assertEquals("REGISTRADA",ficha.historial().get(0).get("estado"));
        }
        assertTrue(casos.buscar(-1).isEmpty());
        assertThrows(ResponseStatusException.class,()->casos.ficha(-1));
    }

    @Test
    void notasTransicionesYCierre() {
        int id = casos.registrar(alta(Casos.Tipo.RECLAMO),"admin");
        UUID token = UUID.randomUUID();
        for (int i=0;i<2;i++) casos.actualizar(id,REGISTRADA,REGISTRADA,"Se llamó al cliente",token,"admin");
        assertThrows(IllegalArgumentException.class,()->casos.actualizar(id,REGISTRADA,CERRADA,"",UUID.randomUUID(),"admin"));
        assertThrows(IllegalArgumentException.class,()->casos.actualizar(id,REGISTRADA,REGISTRADA," ",UUID.randomUUID(),"admin"));
        casos.actualizar(id,REGISTRADA,EN_PROCESO,"",UUID.randomUUID(),"admin");
        casos.actualizar(id,EN_PROCESO,RESUELTA,"Respuesta entregada",UUID.randomUUID(),"admin");
        casos.actualizar(id,RESUELTA,CERRADA,"",UUID.randomUUID(),"admin");
        assertThrows(IllegalArgumentException.class,()->casos.actualizar(id,CERRADA,CERRADA,"Otra nota",UUID.randomUUID(),"admin"));
        var ficha = casos.ficha(id);
        assertEquals("CERRADA",ficha.caso().get("estado"));
        assertEquals(5,ficha.historial().size());
        assertEquals("Se llamó al cliente",ficha.historial().get(1).get("comentario"));
        assertTrue(ficha.historial().stream().allMatch(h -> h.get("fecha_hora") != null && "admin".equals(h.get("nombre_usuario"))));
    }

    @Test
    void actualizacionesSimultaneasRespetanElEstadoOriginal() throws Exception {
        int id = casos.registrar(alta(Casos.Tipo.SOLICITUD),"admin");
        var inicio = new CountDownLatch(1);
        var hilos = Executors.newFixedThreadPool(2);
        Callable<Boolean> trabajo = () -> {
            inicio.await();
            try {
                casos.actualizar(id,REGISTRADA,EN_PROCESO,"Asignado",UUID.randomUUID(),"admin");
                return true;
            } catch (IllegalArgumentException e) { return false; }
        };
        try {
            var a = hilos.submit(trabajo);
            var b = hilos.submit(trabajo);
            inicio.countDown();
            assertNotEquals(a.get(10,TimeUnit.SECONDS),b.get(10,TimeUnit.SECONDS));
            assertEquals(2,casos.ficha(id).historial().size());
        } finally { hilos.shutdownNow(); }
    }
}
