package pe.edu.plazavea;

import com.zaxxer.hikari.HikariDataSource;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("demo")
class Demostracion {
    private final JdbcTemplate db;
    private final Environment entorno;

    Demostracion(JdbcTemplate db, Environment entorno) {
        this.db = db;
        this.entorno = entorno;
    }

    @Bean(destroyMethod="close")
    static HikariDataSource baseDemostracion(Environment entorno) {
        if (!"127.0.0.1".equals(entorno.getProperty("server.address"))) {
            throw new IllegalStateException("El modo demostración solo admite la dirección 127.0.0.1.");
        }
        var datos = new HikariDataSource();
        datos.setJdbcUrl("jdbc:h2:mem:demo-" + UUID.randomUUID() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE");
        datos.setUsername("sa");
        datos.setPassword("");
        datos.setMinimumIdle(1);
        return datos;
    }

    @Transactional
    public void cargar() {
        String clave = entorno.getProperty("APP_DEMO_PASSWORD", "");
        if (clave.isBlank() || clave.length() < 8 || clave.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Define APP_DEMO_PASSWORD con al menos 8 caracteres y hasta 72 bytes UTF-8.");
        }
        String hash = "{bcrypt}" + new BCryptPasswordEncoder().encode(clave);
        Map.of("admin","ADMIN","inventario","INVENTARIO","caja","CAJA","servicio","SERVICIO").forEach((usuario, rol) ->
            db.update("""
                INSERT INTO usuario(nombres,apellidos,nombre_usuario,contrasena_hash,activo,id_rol)
                SELECT ?,'Demo',?,?,TRUE,id_rol FROM rol WHERE nombre=?
                """, usuario,usuario,hash,rol));
        var muestras = new ResourceDatabasePopulator(new ClassPathResource("demo/datos.sql"));
        muestras.setSqlScriptEncoding("UTF-8");
        muestras.execute(db.getDataSource());

        LocalDate hoy = LocalDate.now(ZoneId.of("America/Lima"));
        db.update("""
            INSERT INTO promocion(id_producto,descripcion,precio_promocional,fecha_inicio,fecha_fin)
            SELECT id_producto,'Oferta de demostración',9.50,?,? FROM producto WHERE codigo_sku='DEMO-CAFE'
            """, hoy.minusDays(1),hoy.plusDays(30));
    }
}
