package com.corebarber.turnos.dto;

import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

public final class HorarioDto {

    private HorarioDto() {
    }

    public record Request(
            @NotNull(message = "El día de la semana es obligatorio") DayOfWeek diaSemana,
            @NotNull(message = "La hora de inicio es obligatoria") LocalTime horaInicio,
            @NotNull(message = "La hora de fin es obligatoria") LocalTime horaFin) {
    }

    public record Response(Long id, DayOfWeek diaSemana, LocalTime horaInicio, LocalTime horaFin) {
    }
}
