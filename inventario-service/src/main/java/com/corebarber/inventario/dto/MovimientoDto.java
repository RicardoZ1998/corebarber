package com.corebarber.inventario.dto;

import com.corebarber.inventario.entity.TipoMovimiento;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class MovimientoDto {

    private MovimientoDto() {
    }

    public record Request(
            @NotNull(message = "El tipo de movimiento es obligatorio") TipoMovimiento tipo,
            @NotNull(message = "La cantidad es obligatoria")
            @Min(value = 1, message = "La cantidad mínima es 1") Integer cantidad,
            @Size(max = 255) String motivo,
            Long turnoId) {
    }

    public record Response(Long id, Long productoId, String productoNombre, TipoMovimiento tipo, Integer cantidad,
                           BigDecimal precioUnitario, BigDecimal total, LocalDateTime fecha,
                           String motivo, Long turnoId) {
    }
}
