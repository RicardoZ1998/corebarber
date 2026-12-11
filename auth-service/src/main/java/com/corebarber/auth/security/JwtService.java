package com.corebarber.auth.security;

import com.corebarber.auth.entity.Usuario;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Date;

@Service
public class JwtService {

    private final SecretKey key;
    private final Duration expiracion;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiracion-horas:8}") long expiracionHoras) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expiracion = Duration.ofHours(expiracionHoras);
    }

    public String generar(Usuario usuario) {
        Date ahora = new Date();
        var builder = Jwts.builder()
                .subject(usuario.getUsername())
                .claim("uid", usuario.getId())
                .claim("rol", usuario.getRol().name())
                .issuedAt(ahora)
                .expiration(new Date(ahora.getTime() + expiracion.toMillis()));
        if (usuario.getReferenciaId() != null) {
            builder.claim("ref", usuario.getReferenciaId());
        }
        return builder.signWith(key).compact();
    }

    public long getExpiracionSegundos() {
        return expiracion.toSeconds();
    }
}
