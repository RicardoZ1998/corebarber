package com.corebarber.gateway.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

@Component
public class JwtAuthFilter implements GlobalFilter, Ordered {

    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USERNAME = "X-Username";
    public static final String HEADER_ROLE = "X-User-Role";
    public static final String HEADER_REF = "X-User-Ref";

    private final JwtUtil jwtUtil;
    private final ReglasAcceso reglas;

    public JwtAuthFilter(JwtUtil jwtUtil, ReglasAcceso reglas) {
        this.jwtUtil = jwtUtil;
        this.reglas = reglas;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        HttpMethod metodo = request.getMethod();

        // Nunca confiar en cabeceras de identidad enviadas por el cliente.
        ServerHttpRequest.Builder builder = request.mutate().headers(h -> {
            h.remove(HEADER_USER_ID);
            h.remove(HEADER_USERNAME);
            h.remove(HEADER_ROLE);
            h.remove(HEADER_REF);
        });

        if (HttpMethod.OPTIONS.equals(metodo) || !path.startsWith("/api/") || reglas.esPublica(metodo, path)) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return error(exchange, HttpStatus.UNAUTHORIZED, "Token de autenticación requerido");
        }

        Claims claims;
        try {
            claims = jwtUtil.validar(authHeader.substring(7));
        } catch (JwtException | IllegalArgumentException e) {
            return error(exchange, HttpStatus.UNAUTHORIZED, "Token inválido o expirado");
        }

        String rol = claims.get("rol", String.class);
        Object ref = claims.get("ref");
        String referenciaId = ref != null ? ref.toString() : null;

        if (!reglas.permitido(metodo, path, rol, referenciaId)) {
            return error(exchange, HttpStatus.FORBIDDEN, "No tiene permisos para esta operación");
        }

        builder.header(HEADER_USER_ID, String.valueOf(claims.get("uid")))
                .header(HEADER_USERNAME, claims.getSubject())
                .header(HEADER_ROLE, rol);
        if (referenciaId != null) {
            builder.header(HEADER_REF, referenciaId);
        }
        return chain.filter(exchange.mutate().request(builder.build()).build());
    }

    private Mono<Void> error(ServerWebExchange exchange, HttpStatus status, String mensaje) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"error\":\"%s\",\"message\":\"%s\"}",
                LocalDateTime.now(), status.value(), status.getReasonPhrase(), mensaje);
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
