package pe.edu.plazavea;

import org.springframework.boot.ApplicationRunner;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.JdbcUserDetailsManager;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import javax.sql.DataSource;

@Configuration
class Seguridad {
    @Bean
    SecurityFilterChain permisos(HttpSecurity http) throws Exception {
        return http.authorizeHttpRequests(auth -> auth
            .requestMatchers("/estilos.css", "/error").permitAll()
            .requestMatchers("/reportes", "/reportes/**").hasAnyRole("ADMIN", "INVENTARIO", "SERVICIO")
            .requestMatchers("/atencion/nuevo").hasRole("SERVICIO")
            .requestMatchers("/atencion", "/atencion/**").hasAnyRole("SERVICIO","ADMIN")
            .requestMatchers("/caja", "/caja/**").hasAnyRole("CAJA","ADMIN")
            .requestMatchers("/productos/nuevo", "/inventario/**").hasAnyRole("ADMIN", "INVENTARIO")
            .anyRequest().hasAnyRole("ADMIN","INVENTARIO","CAJA","SERVICIO"))
            .formLogin(login -> login.defaultSuccessUrl("/", true))
            .logout(logout -> logout.logoutSuccessUrl("/login")).build();
    }

    @Bean
    UserDetailsService usuarios(DataSource ds) {
        var users = new JdbcUserDetailsManager(ds);
        users.setUsersByUsernameQuery("SELECT nombre_usuario, contrasena_hash, activo FROM usuario WHERE nombre_usuario=?");
        users.setAuthoritiesByUsernameQuery("""
            SELECT u.nombre_usuario, CONCAT('ROLE_',r.nombre) FROM usuario u
            JOIN rol r ON u.id_rol=r.id_rol WHERE u.nombre_usuario=?
            """);
        return users;
    }

    @Bean
    ApplicationRunner inicializar(JdbcTemplate db, Environment env, ObjectProvider<Demostracion> demostracion) {
        return args -> {
            for (String rol : new String[]{"ADMIN","INVENTARIO","CAJA","SERVICIO"}) {
                db.update("INSERT INTO rol(nombre) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM rol WHERE nombre=?)", rol, rol);
            }
            for (String categoria : new String[]{"Abarrotes","Bebidas","Frescos","Limpieza","Hogar"}) {
                db.update("INSERT INTO categoria(nombre) SELECT ? WHERE NOT EXISTS (SELECT 1 FROM categoria WHERE nombre=?)", categoria, categoria);
            }
            var demo = demostracion.getIfAvailable();
            if (demo != null) {
                demo.cargar();
                return;
            }
            if (db.queryForObject("SELECT COUNT(*) FROM usuario", Integer.class) == 0) {
                String clave = env.getProperty("APP_ADMIN_PASSWORD", "");
                if (clave.isBlank()) throw new IllegalStateException("Define APP_ADMIN_PASSWORD para crear el primer administrador.");
                String hash = "{bcrypt}" + new BCryptPasswordEncoder().encode(clave);
                db.update("""
                    INSERT INTO usuario(nombres,apellidos,nombre_usuario,contrasena_hash,activo,id_rol)
                    SELECT 'Administrador','Local','admin',?,TRUE,id_rol FROM rol WHERE nombre='ADMIN'
                    """, hash);
            }
        };
    }
}
