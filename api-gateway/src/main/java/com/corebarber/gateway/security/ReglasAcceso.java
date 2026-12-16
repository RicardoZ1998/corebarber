package com.corebarber.gateway.security;

import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;

/**
 * Autorización por rol a nivel de gateway. Las reglas de pertenencia
 * (p. ej. que un cliente solo vea sus turnos) se validan en cada microservicio.
 */
@Component
public class ReglasAcceso {

    public static final String ADMIN = "ADMIN";
    public static final String BARBERO = "BARBERO";
    public static final String CLIENTE = "CLIENTE";

    private final AntPathMatcher matcher = new AntPathMatcher();

    public boolean esPublica(HttpMethod metodo, String path) {
        if (HttpMethod.POST.equals(metodo)
                && (path.equals("/api/auth/login") || path.equals("/api/auth/register"))) {
            return true;
        }
        return HttpMethod.GET.equals(metodo)
                && (matcher.match("/api/servicios/**", path) || matcher.match("/api/barberos/**", path)
                    || path.equals("/api/servicios") || path.equals("/api/barberos"));
    }

    public boolean permitido(HttpMethod metodo, String path, String rol, String referenciaId) {
        if (ADMIN.equals(rol)) {
            return true;
        }
        if (!BARBERO.equals(rol) && !CLIENTE.equals(rol)) {
            return false; // rol desconocido o ausente: sin permisos
        }
        boolean esGet = HttpMethod.GET.equals(metodo);

        if (coincide("/api/auth", path)) {
            return true;
        }
        if (coincide("/api/usuarios", path)) {
            return false;
        }
        if (coincide("/api/productos", path) || coincide("/api/movimientos", path)) {
            return BARBERO.equals(rol) && esGet;
        }
        if (coincide("/api/barberos", path) || coincide("/api/servicios", path)) {
            return esGet;
        }
        if (coincide("/api/clientes", path)) {
            if (BARBERO.equals(rol)) {
                return esGet;
            }
            return CLIENTE.equals(rol)
                    && referenciaId != null
                    && path.equals("/api/clientes/" + referenciaId)
                    && (esGet || HttpMethod.PUT.equals(metodo));
        }
        if (coincide("/api/turnos", path)) {
            return true;
        }
        return false;
    }

    private boolean coincide(String base, String path) {
        return path.equals(base) || path.startsWith(base + "/");
    }
}
