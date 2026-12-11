package com.corebarber.inventario.exception;

import org.springframework.http.HttpStatus;
import lombok.Getter;

@Getter
public class ReglaNegocioException extends RuntimeException {

    private final HttpStatus status;

    public ReglaNegocioException(String mensaje) {
        this(HttpStatus.BAD_REQUEST, mensaje);
    }

    public ReglaNegocioException(HttpStatus status, String mensaje) {
        super(mensaje);
        this.status = status;
    }

    public static ReglaNegocioException conflicto(String mensaje) {
        return new ReglaNegocioException(HttpStatus.CONFLICT, mensaje);
    }

    public static ReglaNegocioException prohibido(String mensaje) {
        return new ReglaNegocioException(HttpStatus.FORBIDDEN, mensaje);
    }

    public static ReglaNegocioException noDisponible(String mensaje) {
        return new ReglaNegocioException(HttpStatus.SERVICE_UNAVAILABLE, mensaje);
    }
}
