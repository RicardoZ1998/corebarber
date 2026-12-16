package com.corebarber.auth.security;

import com.corebarber.auth.entity.Rol;
import com.corebarber.auth.entity.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.WeakKeyException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JwtService")
class JwtServiceTest {

    private static final String SECRETO = "clave-de-prueba-con-mas-de-treinta-y-dos-caracteres-0123";
    private final SecretKey clave = Keys.hmacShaKeyFor(SECRETO.getBytes(StandardCharsets.UTF_8));
    private final JwtService service = new JwtService(SECRETO, 8);

    private Usuario usuario(Rol rol, Long ref) {
        Usuario u = new Usuario();
        u.setId(4L);
        u.setUsername("santiago");
        u.setRol(rol);
        u.setReferenciaId(ref);
        return u;
    }

    private Claims leer(String token) {
        return Jwts.parser().verifyWith(clave).build().parseSignedClaims(token).getPayload();
    }

    @Test
    @DisplayName("el token incluye usuario, id, rol y referencia, y expira en 8 horas")
    void contenidoDelToken() {
        Claims c = leer(service.generar(usuario(Rol.CLIENTE, 1L)));

        assertThat(c.getSubject()).isEqualTo("santiago");
        assertThat(c.get("uid", Long.class)).isEqualTo(4L);
        assertThat(c.get("rol", String.class)).isEqualTo("CLIENTE");
        assertThat(c.get("ref", Long.class)).isEqualTo(1L);
        long duracion = c.getExpiration().getTime() - c.getIssuedAt().getTime();
        assertThat(Duration.ofMillis(duracion)).isBetween(Duration.ofHours(8).minusSeconds(2), Duration.ofHours(8).plusSeconds(2));
        assertThat(service.getExpiracionSegundos()).isEqualTo(8 * 3600);
    }

    @Test
    @DisplayName("un usuario sin referencia (administrador) no lleva el claim ref")
    void sinReferencia() {
        assertThat(leer(service.generar(usuario(Rol.ADMIN, null))).containsKey("ref")).isFalse();
    }

    @Test
    @DisplayName("el token no contiene la contraseña ni datos sensibles")
    void sinDatosSensibles() {
        Usuario u = usuario(Rol.CLIENTE, 1L);
        u.setPassword("$2a$10$hashsecreto");
        u.setEmail("correo@privado.com");

        Claims c = leer(service.generar(u));

        assertThat(c.keySet()).doesNotContain("password", "email");
        assertThat(c.toString()).doesNotContain("hashsecreto").doesNotContain("correo@privado.com");
    }

    @Test
    @DisplayName("un token firmado con otra clave no se acepta")
    void firmaAjena() {
        SecretKey otra = Keys.hmacShaKeyFor("otra-clave-distinta-con-mas-de-treinta-y-dos-bytes!!".getBytes(StandardCharsets.UTF_8));
        String falso = Jwts.builder().subject("admin").claim("rol", "ADMIN")
                .expiration(new Date(System.currentTimeMillis() + 60_000)).signWith(otra).compact();

        assertThatThrownBy(() -> leer(falso)).isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("una clave demasiado corta se rechaza al arrancar")
    void claveDebil() {
        assertThatThrownBy(() -> new JwtService("corta", 8)).isInstanceOf(WeakKeyException.class);
    }
}
