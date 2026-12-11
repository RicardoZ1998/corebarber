package com.corebarber.turnos.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

public final class BarberoDto {

    private BarberoDto() {
    }

    public record Request(
            @NotBlank(message = "Los nombres son obligatorios") @Size(max = 80) String nombres,
            @NotBlank(message = "Los apellidos son obligatorios") @Size(max = 80) String apellidos,
            @NotBlank(message = "El teléfono es obligatorio")
            @Pattern(regexp = "^[0-9+ ]{7,20}$", message = "Teléfono inválido") String telefono,
            @NotBlank(message = "El email es obligatorio") @Email(message = "Email inválido") @Size(max = 120) String email,
            @Size(max = 120) String especialidad,
            @Min(value = 0, message = "Los años de experiencia no pueden ser negativos")
            @Max(value = 60, message = "Años de experiencia inválidos") Integer aniosExperiencia,
            Boolean activo) {
    }

    public record Response(
            Long id,
            String nombres,
            String apellidos,
            String nombreCompleto,
            String telefono,
            String email,
            String especialidad,
            Integer aniosExperiencia,
            boolean activo,
            List<HorarioDto.Response> horarios) {
    }
}
