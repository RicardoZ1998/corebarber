package com.corebarber.turnos.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.time.LocalDateTime;

public final class ClienteDto {

    private ClienteDto() {
    }

    public record Request(
            @NotBlank(message = "Los nombres son obligatorios") @Size(max = 80) String nombres,
            @NotBlank(message = "Los apellidos son obligatorios") @Size(max = 80) String apellidos,
            @NotBlank(message = "El teléfono es obligatorio")
            @Pattern(regexp = "^[0-9+ ]{7,20}$", message = "Teléfono inválido") String telefono,
            @NotBlank(message = "El email es obligatorio") @Email(message = "Email inválido") @Size(max = 120) String email,
            @Past(message = "La fecha de nacimiento debe ser pasada") LocalDate fechaNacimiento) {
    }

    public record Response(
            Long id,
            String nombres,
            String apellidos,
            String nombreCompleto,
            String telefono,
            String email,
            LocalDate fechaNacimiento,
            LocalDateTime fechaRegistro) {
    }
}
