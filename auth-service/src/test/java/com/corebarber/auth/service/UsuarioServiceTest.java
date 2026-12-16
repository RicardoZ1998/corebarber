package com.corebarber.auth.service;

import com.corebarber.auth.dto.UsuarioDto;
import com.corebarber.auth.entity.Rol;
import com.corebarber.auth.entity.Usuario;
import com.corebarber.auth.exception.RecursoNoEncontradoException;
import com.corebarber.auth.exception.ReglaNegocioException;
import com.corebarber.auth.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("UsuarioService")
class UsuarioServiceTest {

    /** Para fabricar datos de prueba sin tocar el espía inyectado (que no debe usarse dentro de un when). */
    private static final BCryptPasswordEncoder CODIFICADOR = new BCryptPasswordEncoder(4);

    @Mock UsuarioRepository usuarioRepository;
    @Spy PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    @InjectMocks UsuarioService service;

    private UsuarioDto.Request peticion(String username, String email, String clave, Rol rol, Long ref, Boolean activo) {
        return new UsuarioDto.Request(username, email, clave, rol, ref, activo);
    }

    private Usuario existente(Long id, Rol rol) {
        Usuario u = new Usuario();
        u.setId(id);
        u.setUsername("usuario" + id);
        u.setEmail("u" + id + "@mail.com");
        u.setPassword(CODIFICADOR.encode("clave-vieja"));
        u.setRol(rol);
        u.setActivo(true);
        return u;
    }

    private void esperar(Throwable e, HttpStatus estado) {
        assertThat(e).isInstanceOfSatisfying(ReglaNegocioException.class, r -> assertThat(r.getStatus()).isEqualTo(estado));
    }

    @Test
    @DisplayName("crea un usuario cifrando la contraseña y normalizando el email")
    void crea() {
        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));

        var r = service.crear(peticion(" nuevo ", " Nuevo@Mail.com ", "secreto1", Rol.BARBERO, 3L, null));

        var guardado = org.mockito.ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).save(guardado.capture());
        assertThat(guardado.getValue().getPassword()).isNotEqualTo("secreto1");
        assertThat(passwordEncoder.matches("secreto1", guardado.getValue().getPassword())).isTrue();
        assertThat(r.username()).isEqualTo("nuevo");
        assertThat(r.email()).isEqualTo("nuevo@mail.com");
        assertThat(r.activo()).isTrue();
    }

    @Test
    @DisplayName("la contraseña es obligatoria al crear")
    void exigeContrasena() {
        assertThatThrownBy(() -> service.crear(peticion("nuevo", "n@mail.com", null, Rol.ADMIN, null, null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("contraseña");
        assertThatThrownBy(() -> service.crear(peticion("nuevo", "n@mail.com", "  ", Rol.ADMIN, null, null)))
                .isInstanceOf(ReglaNegocioException.class);
    }

    @Test
    @DisplayName("rechaza usuario o email repetidos (409)")
    void duplicados() {
        when(usuarioRepository.existsByUsernameIgnoreCase("nuevo")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(peticion("nuevo", "n@mail.com", "secreto1", Rol.ADMIN, null, null)))
                .satisfies(e -> esperar(e, HttpStatus.CONFLICT));

        when(usuarioRepository.existsByUsernameIgnoreCase("nuevo")).thenReturn(false);
        when(usuarioRepository.existsByEmailIgnoreCase("n@mail.com")).thenReturn(true);
        assertThatThrownBy(() -> service.crear(peticion("nuevo", "n@mail.com", "secreto1", Rol.ADMIN, null, null)))
                .satisfies(e -> esperar(e, HttpStatus.CONFLICT));
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    @DisplayName("barberos y clientes deben estar asociados a su registro; el administrador no")
    void referenciaSegunRol() {
        assertThatThrownBy(() -> service.crear(peticion("nuevo", "n@mail.com", "secreto1", Rol.CLIENTE, null, null)))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("referenciaId");
        assertThatThrownBy(() -> service.crear(peticion("nuevo", "n@mail.com", "secreto1", Rol.BARBERO, null, null)))
                .isInstanceOf(ReglaNegocioException.class);

        when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> inv.getArgument(0));
        assertThat(service.crear(peticion("admin2", "a2@mail.com", "secreto1", Rol.ADMIN, 99L, null)).referenciaId())
                .as("un administrador no se enlaza a ningún registro").isNull();
    }

    @Test
    @DisplayName("al actualizar sin contraseña se conserva la anterior; con contraseña se vuelve a cifrar")
    void actualizaContrasena() {
        Usuario u = existente(2L, Rol.CLIENTE);
        String hashViejo = u.getPassword();
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(u));

        service.actualizar(2L, peticion("usuario2", "u2@mail.com", null, Rol.CLIENTE, 5L, null), 1L);
        assertThat(u.getPassword()).isEqualTo(hashViejo);

        service.actualizar(2L, peticion("usuario2", "u2@mail.com", "nueva-clave", Rol.CLIENTE, 5L, false), 1L);
        assertThat(u.getPassword()).isNotEqualTo(hashViejo);
        assertThat(passwordEncoder.matches("nueva-clave", u.getPassword())).isTrue();
        assertThat(u.isActivo()).isFalse();
    }

    @Test
    @DisplayName("un administrador no puede quitarse el rol ni desactivarse a sí mismo")
    void noSeAutoDegrada() {
        when(usuarioRepository.findById(1L)).thenReturn(Optional.of(existente(1L, Rol.ADMIN)));

        assertThatThrownBy(() -> service.actualizar(1L, peticion("usuario1", "u1@mail.com", null, Rol.BARBERO, 1L, null), 1L))
                .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("a sí mismo");
        assertThatThrownBy(() -> service.actualizar(1L, peticion("usuario1", "u1@mail.com", null, Rol.ADMIN, null, false), 1L))
                .isInstanceOf(ReglaNegocioException.class);
        assertThat(service.actualizar(1L, peticion("usuario1", "u1@mail.com", null, Rol.ADMIN, null, true), 1L).rol())
                .isEqualTo(Rol.ADMIN);
    }

    @Test
    @DisplayName("no se puede eliminar el propio usuario, pero sí el de otra persona")
    void eliminar() {
        assertThatThrownBy(() -> service.eliminar(1L, 1L)).isInstanceOf(ReglaNegocioException.class);
        verify(usuarioRepository, never()).delete(any());

        Usuario otro = existente(2L, Rol.CLIENTE);
        when(usuarioRepository.findById(2L)).thenReturn(Optional.of(otro));
        service.eliminar(2L, 1L);
        verify(usuarioRepository).delete(otro);

        when(usuarioRepository.findById(3L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.eliminar(3L, 1L)).isInstanceOf(RecursoNoEncontradoException.class);
    }
}
