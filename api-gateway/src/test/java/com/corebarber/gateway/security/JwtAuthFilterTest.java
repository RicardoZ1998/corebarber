package com.corebarber.gateway.security;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Filtro JWT del gateway")
class JwtAuthFilterTest {

    private static final String SECRETO = "clave-de-prueba-con-mas-de-treinta-y-dos-caracteres-0123";
    private static final SecretKey CLAVE = Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8));

    private JwtAuthFilter filtro;
    private final AtomicReference<ServerWebExchange> recibido = new AtomicReference<>();
    private final GatewayFilterChain cadena = ex -> {
        recibido.set(ex);
        return Mono.empty();
    };

    @BeforeEach
    void preparar() {
        filtro = new JwtAuthFilter(new JwtUtil(SECRETO), new ReglasAcceso());
    }

    private String token(String usuario, long uid, String rol, Long ref, long vigenciaMs, SecretKey clave) {
        var b = Jwts.builder().subject(usuario).claim("uid", uid).claim("rol", rol)
                .expiration(new Date(System.currentTimeMillis() + vigenciaMs));
        if (ref != null) {
            b.claim("ref", ref);
        }
        return b.signWith(clave).compact();
    }

    private String tokenValido(String usuario, String rol, Long ref) {
        return token(usuario, 4L, rol, ref, 60_000, CLAVE);
    }

    private MockServerWebExchange ejecutar(MockServerHttpRequest.BaseBuilder<?> peticion) {
        MockServerWebExchange exchange = MockServerWebExchange.from(peticion.build());
        filtro.filter(exchange, cadena).block();
        return exchange;
    }

    private MockServerHttpRequest.BaseBuilder<?> conToken(String metodo, String ruta, String token) {
        return MockServerHttpRequest.method(org.springframework.http.HttpMethod.valueOf(metodo), ruta)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private HttpHeaders cabecerasRecibidasPorElServicio() {
        assertThat(recibido.get()).as("la petición debía llegar al microservicio").isNotNull();
        return recibido.get().getRequest().getHeaders();
    }

    // ------------------------------------------------------------------ rechazos

    @Test
    @DisplayName("sin token en una ruta protegida responde 401 y no llega al microservicio")
    void sinToken() {
        var ex = ejecutar(MockServerHttpRequest.get("/api/turnos"));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(ex.getResponse().getBodyAsString().block()).contains("\"status\":401").contains("Token");
        assertThat(recibido.get()).isNull();
    }

    @Test
    @DisplayName("una cabecera Authorization que no es Bearer responde 401")
    void esquemaIncorrecto() {
        var ex = ejecutar(MockServerHttpRequest.get("/api/turnos").header(HttpHeaders.AUTHORIZATION, "Basic YWRtaW46YWRtaW4="));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(recibido.get()).isNull();
    }

    @Test
    @DisplayName("un token mal formado responde 401")
    void tokenMalFormado() {
        var ex = ejecutar(conToken("GET", "/api/turnos", "abc.def.ghi"));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(recibido.get()).isNull();
    }

    @Test
    @DisplayName("un token expirado responde 401")
    void tokenExpirado() {
        var ex = ejecutar(conToken("GET", "/api/turnos", token("admin", 1L, "ADMIN", null, -60_000, CLAVE)));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(recibido.get()).isNull();
    }

    @Test
    @DisplayName("un token firmado con otra clave (falsificado) responde 401")
    void tokenFalsificado() {
        SecretKey ajena = Keys.hmacShaKeyFor("otra-clave-distinta-con-mas-de-treinta-y-dos-bytes!!".getBytes(StandardCharsets.UTF_8));
        var ex = ejecutar(conToken("GET", "/api/usuarios", token("hacker", 1L, "ADMIN", null, 60_000, ajena)));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(recibido.get()).isNull();
    }

    @Test
    @DisplayName("un token válido sin permiso para la ruta responde 403")
    void sinPermiso() {
        var ex = ejecutar(conToken("GET", "/api/usuarios", tokenValido("santiago", "CLIENTE", 1L)));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(ex.getResponse().getBodyAsString().block()).contains("\"status\":403");
        assertThat(recibido.get()).isNull();
    }

    @Test
    @DisplayName("un cliente no accede al perfil de otro cliente")
    void perfilAjeno() {
        var ex = ejecutar(conToken("GET", "/api/clientes/2", tokenValido("santiago", "CLIENTE", 1L)));

        assertThat(ex.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    // ------------------------------------------------------------------ paso y cabeceras

    @Test
    @DisplayName("con un token válido propaga la identidad en cabeceras para los microservicios")
    void propagaIdentidad() {
        var ex = ejecutar(conToken("GET", "/api/turnos", tokenValido("santiago", "CLIENTE", 1L)));

        assertThat(ex.getResponse().getStatusCode()).isNull(); // no se cortó la petición
        HttpHeaders h = cabecerasRecibidasPorElServicio();
        assertThat(h.getFirst(JwtAuthFilter.HEADER_USER_ID)).isEqualTo("4");
        assertThat(h.getFirst(JwtAuthFilter.HEADER_USERNAME)).isEqualTo("santiago");
        assertThat(h.getFirst(JwtAuthFilter.HEADER_ROLE)).isEqualTo("CLIENTE");
        assertThat(h.getFirst(JwtAuthFilter.HEADER_REF)).isEqualTo("1");
    }

    @Test
    @DisplayName("un administrador (sin referencia) no lleva la cabecera X-User-Ref")
    void adminSinReferencia() {
        ejecutar(conToken("GET", "/api/usuarios", tokenValido("admin", "ADMIN", null)));

        HttpHeaders h = cabecerasRecibidasPorElServicio();
        assertThat(h.getFirst(JwtAuthFilter.HEADER_ROLE)).isEqualTo("ADMIN");
        assertThat(h.containsKey(JwtAuthFilter.HEADER_REF)).isFalse();
    }

    @Test
    @DisplayName("las cabeceras de identidad que envía el cliente se ignoran: manda el token, no la cabecera")
    void identidadFalsificadaEnCabeceras() {
        ejecutar(conToken("GET", "/api/turnos", tokenValido("santiago", "CLIENTE", 1L))
                .header(JwtAuthFilter.HEADER_ROLE, "ADMIN")
                .header(JwtAuthFilter.HEADER_REF, "999")
                .header(JwtAuthFilter.HEADER_USER_ID, "1"));

        HttpHeaders h = cabecerasRecibidasPorElServicio();
        assertThat(h.get(JwtAuthFilter.HEADER_ROLE)).containsExactly("CLIENTE");
        assertThat(h.get(JwtAuthFilter.HEADER_REF)).containsExactly("1");
        assertThat(h.get(JwtAuthFilter.HEADER_USER_ID)).containsExactly("4");
    }

    @Test
    @DisplayName("en rutas públicas también se eliminan las cabeceras de identidad falsificadas")
    void rutaPublicaLimpiaCabeceras() {
        ejecutar(MockServerHttpRequest.get("/api/servicios")
                .header(JwtAuthFilter.HEADER_ROLE, "ADMIN").header(JwtAuthFilter.HEADER_USER_ID, "1"));

        HttpHeaders h = cabecerasRecibidasPorElServicio();
        assertThat(h.containsKey(JwtAuthFilter.HEADER_ROLE)).isFalse();
        assertThat(h.containsKey(JwtAuthFilter.HEADER_USER_ID)).isFalse();
    }

    @Test
    @DisplayName("el login y el registro no exigen token")
    void loginPublico() {
        ejecutar(MockServerHttpRequest.post("/api/auth/login"));
        assertThat(recibido.getAndSet(null)).isNotNull();

        ejecutar(MockServerHttpRequest.post("/api/auth/register"));
        assertThat(recibido.get()).isNotNull();
    }

    @Test
    @DisplayName("las peticiones OPTIONS (preflight de CORS) pasan sin token")
    void preflight() {
        ejecutar(MockServerHttpRequest.options("/api/turnos"));

        assertThat(recibido.get()).isNotNull();
    }

    @Test
    @DisplayName("las rutas fuera de /api/ no se validan (las atiende otro componente)")
    void fueraDeApi() {
        ejecutar(MockServerHttpRequest.get("/actuator/health"));

        assertThat(recibido.get()).isNotNull();
    }
}
