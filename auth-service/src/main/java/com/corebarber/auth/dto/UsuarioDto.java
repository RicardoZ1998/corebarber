package com.corebarber.auth.dto;

import com.corebarber.auth.entity.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public final class UsuarioDto {

    private UsuarioDto() {
    }

    /** La contraseña es obligatoria al crear y opcional al actualizar. */
    public record Request(
            @NotBlank(message = "El usuario es obligatorio")
            @Pattern(regexp = "^[a-zA-Z0-9._-]{4,50}$",
                    message = "El usuario debe tener entre 4 y 50 caracteres (letras, números, . _ -)") String username,
            @NotBlank(message = "El email es obligatorio") @Email(message = "Email inválido") String email,
            @Size(min = 6, max = 100, message = "La contraseña debe tener al menos 6 caracteres") String password,
            @NotNull(message = "El rol es obligatorio") Rol rol,
            Long referenciaId,
            Boolean activo) {
    }

    public record Response(Long id, String username, String email, Rol rol, boolean activo,
                           Long referenciaId, LocalDateTime fechaCreacion) {
    }
}
