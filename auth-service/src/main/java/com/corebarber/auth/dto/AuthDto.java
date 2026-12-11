package com.corebarber.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AuthDto {

    private AuthDto() {
    }

    public record LoginRequest(
            @NotBlank(message = "El usuario es obligatorio") String username,
            @NotBlank(message = "La contraseña es obligatoria") String password) {
    }

    public record RegisterRequest(
            @NotBlank(message = "El usuario es obligatorio")
            @Pattern(regexp = "^[a-zA-Z0-9._-]{4,50}$",
                    message = "El usuario debe tener entre 4 y 50 caracteres (letras, números, . _ -)") String username,
            @NotBlank(message = "La contraseña es obligatoria")
            @Size(min = 6, max = 100, message = "La contraseña debe tener al menos 6 caracteres") String password,
            @NotBlank(message = "El email es obligatorio") @Email(message = "Email inválido") String email,
            @NotBlank(message = "Los nombres son obligatorios") @Size(max = 80) String nombres,
            @NotBlank(message = "Los apellidos son obligatorios") @Size(max = 80) String apellidos,
            @NotBlank(message = "El teléfono es obligatorio")
            @Pattern(regexp = "^[0-9+ ]{7,20}$", message = "Teléfono inválido") String telefono) {
    }

    public record AuthResponse(String token, String tipo, long expiraEnSegundos, UsuarioDto.Response usuario) {
    }
}
