package com.corebarber.auth.service;

import com.corebarber.auth.client.TurnosClient;
import com.corebarber.auth.dto.AuthDto;
import com.corebarber.auth.entity.Rol;
import com.corebarber.auth.entity.Usuario;
import com.corebarber.auth.exception.RecursoNoEncontradoException;
import com.corebarber.auth.exception.ReglaNegocioException;
import com.corebarber.auth.repository.UsuarioRepository;
import com.corebarber.auth.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AuthService")
class AuthServiceTest {

    /** Para fabricar datos de prueba sin tocar el espía inyectado (que no debe usarse dentro de un when). */
    private static final BCryptPasswordEncoder CODIFICADOR = new BCryptPasswordEncoder(4);

    @Mock UsuarioRepository usuarioRepository;
    @Mock JwtService jwtService;
    @Mock TurnosClient turnosClient;
    @Spy PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);
    @Spy ObjectMapper objectMapper = new ObjectMapper();
    @InjectMocks AuthService service;

    @BeforeEach
    void preparar() {
        when(jwtService.generar(any())).thenReturn("token-falso");
        when(jwtService.getExpiracionSegundos()).thenReturn(28800L);
    }

    private static void esperar(Throwable e, HttpStatus estado) {
        assertThat(e).isInstanceOfSatisfying(ReglaNegocioException.class,
                r -> assertThat(r.getStatus()).isEqualTo(estado));
    }

    private Usuario usuario(String username, String clave, Rol rol, boolean activo) {
        Usuario u = new Usuario();
        u.setId(7L);
        u.setUsername(username);
        u.setEmail(username + "@mail.com");
        u.setPassword(CODIFICADOR.encode(clave));
        u.setRol(rol);
        u.setActivo(activo);
        u.setReferenciaId(1L);
        return u;
    }

    // ------------------------------------------------------------------ login

    @Nested
    @DisplayName("Login")
    class Login {

        @Test
        @DisplayName("con credenciales correctas devuelve el token y el usuario, sin la contraseña")
        void correcto() {
            when(usuarioRepository.findByUsernameIgnoreCase("santiago"))
                    .thenReturn(Optional.of(usuario("santiago", "cliente123", Rol.CLIENTE, true)));

            var r = service.login(new AuthDto.LoginRequest("santiago", "cliente123"));

            assertThat(r.token()).isEqualTo("token-falso");
            assertThat(r.tipo()).isEqualTo("Bearer");
            assertThat(r.expiraEnSegundos()).isEqualTo(28800L);
            assertThat(r.usuario().username()).isEqualTo("santiago");
            assertThat(r.usuario().rol()).isEqualTo(Rol.CLIENTE);
            assertThat(r.usuario().toString()).doesNotContain("cliente123").doesNotContain("$2a$");
        }

        @Test
        @DisplayName("ignora espacios alrededor del usuario")
        void recortaElUsuario() {
            when(usuarioRepository.findByUsernameIgnoreCase("admin"))
                    .thenReturn(Optional.of(usuario("admin", "admin123", Rol.ADMIN, true)));

            assertThat(service.login(new AuthDto.LoginRequest("  admin ", "admin123")).token()).isNotBlank();
        }

        @Test
        @DisplayName("contraseña incorrecta y usuario inexistente dan el mismo 401 (no revela cuál falló)")
        void credencialesInvalidas() {
            when(usuarioRepository.findByUsernameIgnoreCase("admin"))
                    .thenReturn(Optional.of(usuario("admin", "admin123", Rol.ADMIN, true)));
            when(usuarioRepository.findByUsernameIgnoreCase("fantasma")).thenReturn(Optional.empty());

            Throwable malaClave = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.login(new AuthDto.LoginRequest("admin", "mala")));
            Throwable noExiste = org.assertj.core.api.Assertions.catchThrowable(
                    () -> service.login(new AuthDto.LoginRequest("fantasma", "x")));

            esperar(malaClave, HttpStatus.UNAUTHORIZED);
            esperar(noExiste, HttpStatus.UNAUTHORIZED);
            assertThat(malaClave.getMessage()).isEqualTo(noExiste.getMessage());
        }

        @Test
        @DisplayName("un usuario desactivado no puede entrar (403)")
        void desactivado() {
            when(usuarioRepository.findByUsernameIgnoreCase("inactivo"))
                    .thenReturn(Optional.of(usuario("inactivo", "clave123", Rol.BARBERO, false)));

            assertThatThrownBy(() -> service.login(new AuthDto.LoginRequest("inactivo", "clave123")))
                    .satisfies(e -> esperar(e, HttpStatus.FORBIDDEN));
        }
    }

    // ------------------------------------------------------------------ registro

    @Nested
    @DisplayName("Registro de clientes")
    class Registro {

        final AuthDto.RegisterRequest peticion = new AuthDto.RegisterRequest(
                " pedro.perez ", "secreto1", " Pedro@Mail.com ", " Pedro ", " Pérez ", " 3150001122 ");

        @BeforeEach
        void exito() {
            when(turnosClient.crearCliente(any())).thenReturn(new TurnosClient.ClienteResponse(42L, "Pedro Pérez", "pedro@mail.com"));
            when(usuarioRepository.save(any(Usuario.class))).thenAnswer(inv -> {
                Usuario u = inv.getArgument(0);
                u.setId(9L);
                return u;
            });
        }

        @Test
        @DisplayName("crea el cliente en turnos y un usuario CLIENTE enlazado a él, con la contraseña cifrada")
        void creaClienteYUsuario() {
            var r = service.registrarCliente(peticion);

            var enviado = ArgumentCaptor.forClass(TurnosClient.ClienteRequest.class);
            verify(turnosClient).crearCliente(enviado.capture());
            assertThat(enviado.getValue()).isEqualTo(
                    new TurnosClient.ClienteRequest("Pedro", "Pérez", "3150001122", "pedro@mail.com"));

            var guardado = ArgumentCaptor.forClass(Usuario.class);
            verify(usuarioRepository).save(guardado.capture());
            Usuario u = guardado.getValue();
            assertThat(u.getUsername()).isEqualTo("pedro.perez");
            assertThat(u.getEmail()).isEqualTo("pedro@mail.com");
            assertThat(u.getRol()).isEqualTo(Rol.CLIENTE);
            assertThat(u.getReferenciaId()).isEqualTo(42L);
            assertThat(u.getPassword()).isNotEqualTo("secreto1");
            assertThat(passwordEncoder.matches("secreto1", u.getPassword())).isTrue();
            assertThat(r.token()).isEqualTo("token-falso");
            assertThat(r.usuario().rol()).isEqualTo(Rol.CLIENTE);
        }

        @Test
        @DisplayName("rechaza un usuario repetido (409) sin crear nada en turnos")
        void usuarioRepetido() {
            when(usuarioRepository.existsByUsernameIgnoreCase("pedro.perez")).thenReturn(true);

            assertThatThrownBy(() -> service.registrarCliente(peticion)).satisfies(e -> esperar(e, HttpStatus.CONFLICT));
            verify(turnosClient, never()).crearCliente(any());
        }

        @Test
        @DisplayName("rechaza un email repetido (409) sin crear nada en turnos")
        void emailRepetido() {
            when(usuarioRepository.existsByEmailIgnoreCase("pedro@mail.com")).thenReturn(true);

            assertThatThrownBy(() -> service.registrarCliente(peticion)).satisfies(e -> esperar(e, HttpStatus.CONFLICT));
            verify(turnosClient, never()).crearCliente(any());
        }

        @Test
        @DisplayName("si turnos rechaza los datos (4xx), se devuelve su mensaje y su código")
        void turnosRechaza() {
            when(turnosClient.crearCliente(any())).thenThrow(respuesta(409, "{\"message\":\"Ya existe un cliente con el email x\"}"));

            assertThatThrownBy(() -> service.registrarCliente(peticion)).satisfies(e -> {
                esperar(e, HttpStatus.CONFLICT);
                assertThat(e.getMessage()).contains("Ya existe un cliente");
            });
            verify(usuarioRepository, never()).save(any());
        }

        @Test
        @DisplayName("si turnos devuelve errores de validación, se muestra el primero")
        void erroresDeValidacion() {
            when(turnosClient.crearCliente(any()))
                    .thenThrow(respuesta(400, "{\"message\":\"Datos inválidos\",\"errors\":{\"telefono\":\"Teléfono inválido\"}}"));

            assertThatThrownBy(() -> service.registrarCliente(peticion)).satisfies(e -> {
                esperar(e, HttpStatus.BAD_REQUEST);
                assertThat(e.getMessage()).isEqualTo("Teléfono inválido");
            });
        }

        @Test
        @DisplayName("si turnos está caído (5xx), responde 503 con un mensaje claro")
        void turnosCaido() {
            when(turnosClient.crearCliente(any())).thenThrow(respuesta(500, "{}"));

            assertThatThrownBy(() -> service.registrarCliente(peticion)).satisfies(e -> {
                esperar(e, HttpStatus.SERVICE_UNAVAILABLE);
                assertThat(e.getMessage()).contains("Intente más tarde");
            });
            verify(usuarioRepository, never()).save(any());
        }

        @Test
        @DisplayName("si falla al guardar el usuario, deshace el cliente creado en turnos (sin huérfanos)")
        void compensaCuandoFallaElUsuario() {
            when(usuarioRepository.save(any(Usuario.class))).thenThrow(new DataIntegrityViolationException("usuario duplicado"));

            assertThatThrownBy(() -> service.registrarCliente(peticion)).isInstanceOf(DataIntegrityViolationException.class);
            verify(turnosClient).eliminarCliente(42L);
        }

        @Test
        @DisplayName("si además falla la compensación, se propaga el error original")
        void falloDeLaCompensacion() {
            when(usuarioRepository.save(any(Usuario.class))).thenThrow(new DataIntegrityViolationException("usuario duplicado"));
            doThrow(respuesta(503, "{}")).when(turnosClient).eliminarCliente(42L);

            assertThatThrownBy(() -> service.registrarCliente(peticion))
                    .isInstanceOf(DataIntegrityViolationException.class).hasMessageContaining("usuario duplicado");
        }

        @Test
        @DisplayName("no se compensa cuando todo sale bien")
        void sinCompensacionSiHayExito() {
            service.registrarCliente(peticion);

            verify(turnosClient, never()).eliminarCliente(any());
        }
    }

    // ------------------------------------------------------------------ usuario actual

    @Test
    @DisplayName("/me exige estar autenticado y que el usuario exista")
    void usuarioActual() {
        assertThatThrownBy(() -> service.actual(null)).satisfies(e -> esperar(e, HttpStatus.UNAUTHORIZED));

        when(usuarioRepository.findById(99L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.actual(99L)).isInstanceOf(RecursoNoEncontradoException.class);

        Usuario u = usuario("admin", "admin123", Rol.ADMIN, true);
        when(usuarioRepository.findById(7L)).thenReturn(Optional.of(u));
        assertThat(service.actual(7L)).isSameAs(u);
    }

    private FeignException respuesta(int status, String cuerpo) {
        Request peticion = Request.create(Request.HttpMethod.POST, "http://turnos-service/api/clientes",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, new RequestTemplate());
        return FeignException.errorStatus("crearCliente",
                feign.Response.builder().status(status).reason("x").request(peticion)
                        .headers(Collections.emptyMap()).body(cuerpo, StandardCharsets.UTF_8).build());
    }
}
