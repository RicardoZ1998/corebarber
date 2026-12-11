package com.corebarber.auth.service;

import com.corebarber.auth.dto.UsuarioDto;
import com.corebarber.auth.entity.Rol;
import com.corebarber.auth.entity.Usuario;
import com.corebarber.auth.exception.RecursoNoEncontradoException;
import com.corebarber.auth.exception.ReglaNegocioException;
import com.corebarber.auth.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public static UsuarioDto.Response toResponse(Usuario u) {
        return new UsuarioDto.Response(u.getId(), u.getUsername(), u.getEmail(), u.getRol(), u.isActivo(),
                u.getReferenciaId(), u.getFechaCreacion());
    }

    @Transactional(readOnly = true)
    public List<UsuarioDto.Response> listar() {
        return usuarioRepository.findAll(Sort.by("username")).stream().map(UsuarioService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioDto.Response obtener(Long id) {
        return toResponse(buscar(id));
    }

    public UsuarioDto.Response crear(UsuarioDto.Request request) {
        if (request.password() == null || request.password().isBlank()) {
            throw new ReglaNegocioException("La contraseña es obligatoria");
        }
        validar(request, null);
        Usuario usuario = new Usuario();
        aplicar(usuario, request);
        return toResponse(usuarioRepository.save(usuario));
    }

    public UsuarioDto.Response actualizar(Long id, UsuarioDto.Request request, Long usuarioActualId) {
        Usuario usuario = buscar(id);
        validar(request, id);
        if (id.equals(usuarioActualId) && (request.rol() != Rol.ADMIN || Boolean.FALSE.equals(request.activo()))) {
            throw new ReglaNegocioException("No puede quitarse el rol de administrador ni desactivarse a sí mismo");
        }
        aplicar(usuario, request);
        return toResponse(usuario);
    }

    public void eliminar(Long id, Long usuarioActualId) {
        if (id.equals(usuarioActualId)) {
            throw new ReglaNegocioException("No puede eliminar su propio usuario");
        }
        usuarioRepository.delete(buscar(id));
    }

    private void validar(UsuarioDto.Request request, Long id) {
        String username = request.username().trim();
        String email = request.email().trim();
        boolean usernameEnUso = id == null
                ? usuarioRepository.existsByUsernameIgnoreCase(username)
                : usuarioRepository.existsByUsernameIgnoreCaseAndIdNot(username, id);
        if (usernameEnUso) {
            throw ReglaNegocioException.conflicto("El nombre de usuario ya está en uso");
        }
        boolean emailEnUso = id == null
                ? usuarioRepository.existsByEmailIgnoreCase(email)
                : usuarioRepository.existsByEmailIgnoreCaseAndIdNot(email, id);
        if (emailEnUso) {
            throw ReglaNegocioException.conflicto("Ya existe un usuario con ese email");
        }
        if (request.rol() != Rol.ADMIN && request.referenciaId() == null) {
            throw new ReglaNegocioException("Los usuarios " + request.rol()
                    + " deben estar asociados a un registro (referenciaId)");
        }
    }

    private void aplicar(Usuario usuario, UsuarioDto.Request request) {
        usuario.setUsername(request.username().trim());
        usuario.setEmail(request.email().trim().toLowerCase());
        usuario.setRol(request.rol());
        usuario.setReferenciaId(request.rol() == Rol.ADMIN ? null : request.referenciaId());
        if (request.activo() != null) {
            usuario.setActivo(request.activo());
        }
        if (request.password() != null && !request.password().isBlank()) {
            usuario.setPassword(passwordEncoder.encode(request.password()));
        }
    }

    private Usuario buscar(Long id) {
        return usuarioRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario", id));
    }
}
