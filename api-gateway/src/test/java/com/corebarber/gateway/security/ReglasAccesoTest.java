package com.corebarber.gateway.security;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpMethod;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Autorización por rol en el gateway")
class ReglasAccesoTest {

    private final ReglasAcceso reglas = new ReglasAcceso();

    // ------------------------------------------------------------------ rutas públicas

    @ParameterizedTest(name = "{0} {1} es público")
    @CsvSource({
            "POST, /api/auth/login",
            "POST, /api/auth/register",
            "GET,  /api/servicios",
            "GET,  /api/servicios/3",
            "GET,  /api/barberos",
            "GET,  /api/barberos/1",
            "GET,  /api/barberos/1/horarios"
    })
    void rutasPublicas(String metodo, String ruta) {
        assertThat(reglas.esPublica(HttpMethod.valueOf(metodo), ruta)).isTrue();
    }

    @ParameterizedTest(name = "{0} {1} exige autenticación")
    @CsvSource({
            "GET,    /api/auth/login",
            "GET,    /api/auth/me",
            "POST,   /api/servicios",
            "PUT,    /api/servicios/1",
            "DELETE, /api/barberos/1",
            "POST,   /api/barberos",
            "GET,    /api/turnos",
            "GET,    /api/clientes",
            "GET,    /api/productos",
            "GET,    /api/usuarios"
    })
    void rutasProtegidas(String metodo, String ruta) {
        assertThat(reglas.esPublica(HttpMethod.valueOf(metodo), ruta)).isFalse();
    }

    // ------------------------------------------------------------------ administrador

    @ParameterizedTest(name = "ADMIN {0} {1}")
    @CsvSource({
            "GET,    /api/usuarios", "POST,   /api/usuarios", "DELETE, /api/usuarios/2",
            "POST,   /api/servicios", "DELETE, /api/servicios/1",
            "POST,   /api/barberos", "PUT,    /api/barberos/1/horarios/2",
            "DELETE, /api/clientes/1", "POST,   /api/productos", "DELETE, /api/turnos/1"
    })
    void adminPuedeTodo(String metodo, String ruta) {
        assertThat(reglas.permitido(HttpMethod.valueOf(metodo), ruta, "ADMIN", null)).isTrue();
    }

    // ------------------------------------------------------------------ barbero

    @ParameterizedTest(name = "BARBERO puede {0} {1}")
    @CsvSource({
            "GET,   /api/productos", "GET,   /api/productos/4/movimientos", "GET,   /api/movimientos",
            "GET,   /api/clientes", "GET,   /api/clientes/3",
            "GET,   /api/barberos", "GET,   /api/servicios",
            "GET,   /api/turnos", "POST,  /api/turnos", "PATCH, /api/turnos/1/estado", "POST,  /api/turnos/1/productos",
            "GET,   /api/auth/me"
    })
    void barberoPermitido(String metodo, String ruta) {
        assertThat(reglas.permitido(HttpMethod.valueOf(metodo), ruta, "BARBERO", "1")).isTrue();
    }

    @ParameterizedTest(name = "BARBERO NO puede {0} {1}")
    @CsvSource({
            "POST,   /api/productos", "PUT,    /api/productos/1", "DELETE, /api/productos/1",
            "POST,   /api/productos/1/movimientos",
            "POST,   /api/clientes", "PUT,    /api/clientes/1", "DELETE, /api/clientes/1",
            "POST,   /api/barberos", "PUT,    /api/barberos/1", "DELETE, /api/barberos/1",
            "POST,   /api/servicios", "PUT,    /api/servicios/1", "DELETE, /api/servicios/1",
            "GET,    /api/usuarios", "POST,   /api/usuarios", "DELETE, /api/usuarios/1",
            "GET,    /api/desconocido"
    })
    void barberoDenegado(String metodo, String ruta) {
        assertThat(reglas.permitido(HttpMethod.valueOf(metodo), ruta, "BARBERO", "1")).isFalse();
    }

    // ------------------------------------------------------------------ cliente

    @ParameterizedTest(name = "CLIENTE puede {0} {1}")
    @CsvSource({
            "GET,   /api/clientes/5", "PUT,   /api/clientes/5",
            "GET,   /api/turnos", "POST,  /api/turnos", "PATCH, /api/turnos/1/estado", "GET,   /api/turnos/disponibilidad",
            "GET,   /api/servicios", "GET,   /api/barberos",
            "GET,   /api/auth/me"
    })
    void clientePermitido(String metodo, String ruta) {
        assertThat(reglas.permitido(HttpMethod.valueOf(metodo), ruta, "CLIENTE", "5")).isTrue();
    }

    @ParameterizedTest(name = "CLIENTE NO puede {0} {1}")
    @CsvSource({
            "GET,    /api/clientes", "GET,    /api/clientes/6", "PUT,    /api/clientes/6",
            "DELETE, /api/clientes/5", "POST,   /api/clientes",
            "GET,    /api/clientes/55",
            "GET,    /api/usuarios", "POST,   /api/usuarios",
            "GET,    /api/productos", "GET,    /api/movimientos", "POST,   /api/productos/1/movimientos",
            "POST,   /api/servicios", "DELETE, /api/barberos/1"
    })
    void clienteDenegado(String metodo, String ruta) {
        assertThat(reglas.permitido(HttpMethod.valueOf(metodo), ruta, "CLIENTE", "5")).isFalse();
    }

    @Test
    @DisplayName("un cliente sin ficha asociada no accede a ningún cliente, ni siquiera al suyo")
    void clienteSinReferencia() {
        assertThat(reglas.permitido(HttpMethod.GET, "/api/clientes/5", "CLIENTE", null)).isFalse();
    }

    @Test
    @DisplayName("un rol desconocido o ausente no obtiene permisos")
    void rolDesconocido() {
        assertThat(reglas.permitido(HttpMethod.GET, "/api/turnos", "SUPERUSUARIO", null)).as("rol inventado").isFalse();
        assertThat(reglas.permitido(HttpMethod.GET, "/api/auth/me", "SUPERUSUARIO", null)).isFalse();
        assertThat(reglas.permitido(HttpMethod.GET, "/api/productos", null, null)).isFalse();
    }

    @Test
    @DisplayName("una ruta que solo empieza igual no se confunde con la protegida (/api/usuariosX)")
    void prefijosNoSeConfunden() {
        assertThat(reglas.permitido(HttpMethod.GET, "/api/usuarios-otro", "BARBERO", "1")).isFalse();
        assertThat(reglas.permitido(HttpMethod.GET, "/api/productosX", "BARBERO", "1")).isFalse();
    }
}
