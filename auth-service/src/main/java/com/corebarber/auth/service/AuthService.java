package com.corebarber.auth.service;

import com.corebarber.auth.client.TurnosClient;
import com.corebarber.auth.dto.AuthDto;
import com.corebarber.auth.entity.Rol;
import com.corebarber.auth.entity.Usuario;
import com.corebarber.auth.exception.RecursoNoEncontradoException;
import com.corebarber.auth.exception.ReglaNegocioException;
import com.corebarber.auth.repository.UsuarioRepository;
import com.corebarber.auth.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TurnosClient turnosClient;
    private final ObjectMapper objectMapper;

    @Transactional(readOnly = true)
    public AuthDto.AuthResponse login(AuthDto.LoginRequest request) {
        Usuario usuario = usuarioRepository.findByUsernameIgnoreCase(request.username().trim())
                .filter(u -> passwordEncoder.matches(request.password(), u.getPassword()))
                .orElseThrow(() -> new ReglaNegocioException(HttpStatus.UNAUTHORIZED,
                        "Usuario o contraseña incorrectos"));
        if (!usuario.isActivo()) {
            throw ReglaNegocioException.prohibido("El usuario está desactivado");
        }
        return respuesta(usuario);
    }

    @Transactional
    public AuthDto.AuthResponse registrarCliente(AuthDto.RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();
        if (usuarioRepository.existsByUsernameIgnoreCase(username)) {
            throw ReglaNegocioException.conflicto("El nombre de usuario ya está en uso");
        }
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            throw ReglaNegocioException.conflicto("Ya existe una cuenta con ese email");
        }

        TurnosClient.ClienteResponse cliente = crearClienteEnTurnos(new TurnosClient.ClienteRequest(
                request.nombres().trim(), request.apellidos().trim(), request.telefono().trim(), email));

        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(request.password()));
        usuario.setRol(Rol.CLIENTE);
        usuario.setReferenciaId(cliente.id());
        try {
            return respuesta(usuarioRepository.save(usuario));
        } catch (RuntimeException e) {
            // El cliente ya existe en otra base de datos (no hay transacción distribuida): se compensa.
            // Ocurre, por ejemplo, si dos registros con el mismo usuario pasan a la vez la validación previa.
            compensarCliente(cliente.id());
            throw e;
        }
    }

    private void compensarCliente(Long clienteId) {
        try {
            turnosClient.eliminarCliente(clienteId);
        } catch (Exception e) {
            log.error("No se pudo deshacer el cliente #{} en turnos-service tras fallar el registro; "
                    + "queda un cliente sin usuario que debe eliminarse manualmente", clienteId, e);
        }
    }

    @Transactional(readOnly = true)
    public Usuario actual(Long usuarioId) {
        if (usuarioId == null) {
            throw new ReglaNegocioException(HttpStatus.UNAUTHORIZED, "No autenticado");
        }
        return usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario", usuarioId));
    }

    private TurnosClient.ClienteResponse crearClienteEnTurnos(TurnosClient.ClienteRequest request) {
        try {
            return turnosClient.crearCliente(request);
        } catch (FeignException e) {
            if (e.status() >= 400 && e.status() < 500) {
                throw new ReglaNegocioException(HttpStatus.valueOf(e.status()), mensajeDe(e));
            }
            log.error("No se pudo crear el cliente en turnos-service", e);
            throw ReglaNegocioException.noDisponible(
                    "No es posible completar el registro en este momento. Intente más tarde.");
        }
    }

    private String mensajeDe(FeignException e) {
        try {
            JsonNode body = objectMapper.readTree(e.contentUTF8());
            if (body.hasNonNull("errors") && body.get("errors").size() > 0) {
                return body.get("errors").elements().next().asText();
            }
            if (body.hasNonNull("message")) {
                return body.get("message").asText();
            }
        } catch (Exception ignored) {
            // cuerpo no JSON
        }
        return "No se pudo registrar el cliente";
    }

    private AuthDto.AuthResponse respuesta(Usuario usuario) {
        return new AuthDto.AuthResponse(jwtService.generar(usuario), "Bearer",
                jwtService.getExpiracionSegundos(), UsuarioService.toResponse(usuario));
    }
}
