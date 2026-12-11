package com.corebarber.turnos.entity;

import java.util.Set;

public enum EstadoTurno {
    PENDIENTE,
    CONFIRMADO,
    COMPLETADO,
    CANCELADO,
    NO_ASISTIO;

    public static final Set<EstadoTurno> ACTIVOS = Set.of(PENDIENTE, CONFIRMADO);

    public boolean puedeCambiarA(EstadoTurno nuevo) {
        return switch (this) {
            case PENDIENTE -> nuevo == CONFIRMADO || nuevo == CANCELADO;
            case CONFIRMADO -> nuevo == COMPLETADO || nuevo == CANCELADO || nuevo == NO_ASISTIO;
            default -> false;
        };
    }
}
