package com.corebarber.turnos.dto;

/**
 * Identidad propagada por el API Gateway en las cabeceras X-User-Role y X-User-Ref.
 * Si no hay rol, la petición es interna (otro microservicio o Swagger local).
 */
public record UsuarioActual(String rol, Long referenciaId) {

    public static final String HEADER_ROLE = "X-User-Role";
    public static final String HEADER_REF = "X-User-Ref";

    public boolean esCliente() {
        return "CLIENTE".equals(rol);
    }

    public boolean esBarbero() {
        return "BARBERO".equals(rol);
    }

    public boolean esAdminOInterno() {
        return rol == null || "ADMIN".equals(rol);
    }
}
