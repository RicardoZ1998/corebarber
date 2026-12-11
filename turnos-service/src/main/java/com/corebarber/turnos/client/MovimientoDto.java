package com.corebarber.turnos.client;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class MovimientoDto {

    private MovimientoDto() {
    }

    public record Request(String tipo, Integer cantidad, String motivo, Long turnoId) {
    }

    public record Response(Long id, Long productoId, String productoNombre, String tipo, Integer cantidad,
                           BigDecimal precioUnitario, BigDecimal total, LocalDateTime fecha,
                           String motivo, Long turnoId) {
    }
}
