package com.corebarber.turnos.dto;

import com.corebarber.turnos.entity.EstadoTurno;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class TurnoDto {

    private TurnoDto() {
    }

    public record Request(
            Long clienteId,
            @NotNull(message = "El barbero es obligatorio") Long barberoId,
            @NotNull(message = "El servicio es obligatorio") Long servicioId,
            @NotNull(message = "La fecha es obligatoria")
            @FutureOrPresent(message = "La fecha no puede ser pasada") LocalDate fecha,
            @NotNull(message = "La hora es obligatoria") LocalTime horaInicio,
            @Size(max = 255) String observaciones) {
    }

    public record CambioEstado(@NotNull(message = "El estado es obligatorio") EstadoTurno estado) {
    }

    public record Response(
            Long id,
            LocalDate fecha,
            LocalTime horaInicio,
            LocalTime horaFin,
            EstadoTurno estado,
            BigDecimal precio,
            String observaciones,
            LocalDateTime fechaCreacion,
            Long clienteId,
            String clienteNombre,
            String clienteTelefono,
            Long barberoId,
            String barberoNombre,
            Long servicioId,
            String servicioNombre,
            Integer duracionMinutos) {
    }

    public record Disponibilidad(Long barberoId, LocalDate fecha, Long servicioId,
                                 Integer duracionMinutos, List<LocalTime> horas) {
    }

    public record VentaProducto(
            @NotNull(message = "El producto es obligatorio") Long productoId,
            @NotNull(message = "La cantidad es obligatoria")
            @Min(value = 1, message = "La cantidad mínima es 1") Integer cantidad) {
    }
}
