package com.corebarber.turnos.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ServicioDto {

    private ServicioDto() {
    }

    public record Request(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 80) String nombre,
            @Size(max = 255) String descripcion,
            @NotNull(message = "El precio es obligatorio")
            @DecimalMin(value = "0.0", inclusive = false, message = "El precio debe ser mayor a 0") BigDecimal precio,
            @NotNull(message = "La duración es obligatoria")
            @Min(value = 10, message = "La duración mínima es 10 minutos")
            @Max(value = 240, message = "La duración máxima es 240 minutos") Integer duracionMinutos,
            Boolean activo) {
    }

    public record Response(Long id, String nombre, String descripcion, BigDecimal precio,
                           Integer duracionMinutos, boolean activo) {
    }
}
