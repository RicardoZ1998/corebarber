package com.corebarber.auth.controller;

import com.corebarber.auth.dto.AuthDto;
import com.corebarber.auth.dto.UsuarioDto;
import com.corebarber.auth.service.AuthService;
import com.corebarber.auth.service.UsuarioService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
@Tag(name = "Autenticación")
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public AuthDto.AuthResponse login(@Valid @RequestBody AuthDto.LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthDto.AuthResponse registrar(@Valid @RequestBody AuthDto.RegisterRequest request) {
        return authService.registrarCliente(request);
    }

    @GetMapping("/me")
    public UsuarioDto.Response me(@Parameter(hidden = true)
                                  @RequestHeader(value = "X-User-Id", required = false) Long usuarioId) {
        return UsuarioService.toResponse(authService.actual(usuarioId));
    }
}
