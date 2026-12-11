package com.corebarber.auth.config;

import com.corebarber.auth.entity.Rol;
import com.corebarber.auth.entity.Usuario;
import com.corebarber.auth.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Usuarios iniciales. Se crean desde código (y no con data.sql) porque las
 * contraseñas deben guardarse cifradas con BCrypt.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        if (usuarioRepository.count() > 0) {
            return;
        }
        crear("admin", "admin@corebarber.com", "admin123", Rol.ADMIN, null);
        crear("andres", "andres.restrepo@corebarber.com", "barbero123", Rol.BARBERO, 1L);
        crear("julian", "julian.morales@corebarber.com", "barbero123", Rol.BARBERO, 2L);
        crear("santiago", "santiago.gomez@mail.com", "cliente123", Rol.CLIENTE, 1L);
        log.info("Usuarios iniciales creados: admin/admin123, andres/barbero123, santiago/cliente123");
    }

    private void crear(String username, String email, String password, Rol rol, Long referenciaId) {
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setEmail(email);
        usuario.setPassword(passwordEncoder.encode(password));
        usuario.setRol(rol);
        usuario.setReferenciaId(referenciaId);
        usuarioRepository.save(usuario);
    }
}
