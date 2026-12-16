package com.corebarber.turnos.service;

import com.corebarber.turnos.client.InventarioClient;
import com.corebarber.turnos.client.MovimientoDto;
import com.corebarber.turnos.dto.TurnoDto;
import com.corebarber.turnos.dto.UsuarioActual;
import com.corebarber.turnos.entity.Barbero;
import com.corebarber.turnos.entity.Cliente;
import com.corebarber.turnos.entity.EstadoTurno;
import com.corebarber.turnos.entity.HorarioBarbero;
import com.corebarber.turnos.entity.Servicio;
import com.corebarber.turnos.entity.Turno;
import com.corebarber.turnos.exception.RecursoNoEncontradoException;
import com.corebarber.turnos.exception.ReglaNegocioException;
import com.corebarber.turnos.repository.BarberoRepository;
import com.corebarber.turnos.repository.ClienteRepository;
import com.corebarber.turnos.repository.HorarioBarberoRepository;
import com.corebarber.turnos.repository.ServicioRepository;
import com.corebarber.turnos.repository.TurnoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de las reglas de negocio de los turnos, con repositorios simulados y un reloj fijo:
 * "ahora" es siempre el miércoles 16/12/2026 a las 10:00 (hora de Bogotá).
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TurnoService")
class TurnoServiceTest {

    private static final ZoneId ZONA = ZoneId.of("America/Bogota");
    private static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-16T15:00:00Z"), ZONA); // 10:00 Bogotá
    private static final LocalDate HOY = LocalDate.of(2026, 12, 16);
    private static final LocalDate MANANA = HOY.plusDays(1);

    private static final UsuarioActual ADMIN = new UsuarioActual("ADMIN", null);
    private static final UsuarioActual INTERNO = new UsuarioActual(null, null);
    private static final UsuarioActual CLIENTE_10 = new UsuarioActual("CLIENTE", 10L);
    private static final UsuarioActual BARBERO_1 = new UsuarioActual("BARBERO", 1L);

    @Mock TurnoRepository turnoRepository;
    @Mock ClienteRepository clienteRepository;
    @Mock BarberoRepository barberoRepository;
    @Mock ServicioRepository servicioRepository;
    @Mock HorarioBarberoRepository horarioRepository;
    @Mock InventarioClient inventarioClient;

    TurnoService service;
    Cliente cliente10;
    Barbero barbero1;
    Barbero barbero2;
    Servicio fade; // 45 min, $30.000

    @BeforeEach
    void preparar() {
        service = new TurnoService(turnoRepository, clienteRepository, barberoRepository, servicioRepository,
                horarioRepository, inventarioClient, RELOJ, 30, 2);

        cliente10 = cliente(10L);
        barbero1 = barbero(1L, true);
        barbero2 = barbero(2L, true);
        fade = servicio(2L, 45, true);

        when(clienteRepository.findById(10L)).thenReturn(Optional.of(cliente10));
        when(clienteRepository.findByIdParaActualizar(10L)).thenReturn(Optional.of(cliente10));
        when(barberoRepository.findById(1L)).thenReturn(Optional.of(barbero1));
        when(barberoRepository.findByIdParaActualizar(1L)).thenReturn(Optional.of(barbero1));
        when(barberoRepository.findById(2L)).thenReturn(Optional.of(barbero2));
        when(barberoRepository.findByIdParaActualizar(2L)).thenReturn(Optional.of(barbero2));
        when(servicioRepository.findById(2L)).thenReturn(Optional.of(fade));
        when(horarioRepository.findByBarberoIdAndDiaSemana(anyLong(), any()))
                .thenReturn(Optional.of(horario("09:00", "19:00")));
        when(turnoRepository.findSolapadosBarbero(anyLong(), any(), any(), any(), anyCollection())).thenReturn(List.of());
        when(turnoRepository.findSolapadosCliente(anyLong(), any(), any(), any(), anyCollection())).thenReturn(List.of());
        when(turnoRepository.save(any(Turno.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    // ------------------------------------------------------------------ crear

    @Nested
    @DisplayName("Crear un turno")
    class Crear {

        @Test
        @DisplayName("calcula la hora de fin con la duración del servicio y fija el precio vigente")
        void calculaHoraFinYPrecio() {
            var respuesta = service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN);

            assertThat(respuesta.horaInicio()).isEqualTo(LocalTime.of(10, 0));
            assertThat(respuesta.horaFin()).isEqualTo(LocalTime.of(10, 45));
            assertThat(respuesta.precio()).isEqualByComparingTo("30000");
            assertThat(respuesta.estado()).isEqualTo(EstadoTurno.PENDIENTE);
            assertThat(respuesta.clienteId()).isEqualTo(10L);
        }

        @Test
        @DisplayName("un cliente siempre reserva a su nombre, aunque envíe otro clienteId")
        void clienteUsaSuPropiaReferencia() {
            var respuesta = service.crear(solicitud(99L, 1L, MANANA, "10:00"), CLIENTE_10);

            assertThat(respuesta.clienteId()).isEqualTo(10L);
            verify(clienteRepository, never()).findById(99L);
        }

        @Test
        @DisplayName("un cliente sin ficha asociada no puede reservar (403)")
        void clienteSinReferencia() {
            assertThatThrownBy(() -> service.crear(solicitud(null, 1L, MANANA, "10:00"), new UsuarioActual("CLIENTE", null)))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("el personal debe indicar el cliente")
        void personalDebeIndicarCliente() {
            assertThatThrownBy(() -> service.crear(solicitud(null, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("cliente es obligatorio");
        }

        @Test
        @DisplayName("un barbero puede registrar turnos para cualquier barbero")
        void barberoCreaParaOtroBarbero() {
            var respuesta = service.crear(solicitud(10L, 2L, MANANA, "10:00"), BARBERO_1);

            assertThat(respuesta.barberoId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("rechaza una hora que ya pasó hoy")
        void rechazaPasado() {
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, HOY, "09:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("pasado");
        }

        @Test
        @DisplayName("acepta una hora posterior a la actual el mismo día")
        void aceptaMasTardeHoy() {
            assertThat(service.crear(solicitud(10L, 1L, HOY, "11:00"), ADMIN).fecha()).isEqualTo(HOY);
        }

        @Test
        @DisplayName("no permite que el turno pase de la medianoche")
        void noPasaDeMedianoche() {
            fade.setDuracionMinutos(240);
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "22:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("medianoche");
        }

        @Test
        @DisplayName("rechaza un barbero inactivo")
        void barberoInactivo() {
            barbero1.setActivo(false);
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está disponible");
        }

        @Test
        @DisplayName("rechaza un servicio inactivo")
        void servicioInactivo() {
            fade.setActivo(false);
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no está disponible");
        }

        @Test
        @DisplayName("rechaza un día en que el barbero no trabaja")
        void barberoNoAtiendeEseDia() {
            when(horarioRepository.findByBarberoIdAndDiaSemana(anyLong(), any())).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("no atiende");
        }

        @Test
        @DisplayName("rechaza un turno que empieza antes del horario del barbero")
        void antesDelHorario() {
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "08:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("dentro del horario");
        }

        @Test
        @DisplayName("rechaza un turno que termina después del horario del barbero")
        void despuesDelHorario() {
            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "18:30"), ADMIN)) // termina 19:15
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("dentro del horario");
        }

        @Test
        @DisplayName("acepta un turno que termina justo al cierre")
        void terminaAlCierre() {
            assertThat(service.crear(solicitud(10L, 1L, MANANA, "18:15"), ADMIN).horaFin())
                    .isEqualTo(LocalTime.of(19, 0));
        }

        @Test
        @DisplayName("devuelve 409 si el barbero ya tiene un turno que se cruza")
        void cruceConBarbero() {
            when(turnoRepository.findSolapadosBarbero(eq(1L), eq(MANANA), any(), any(), anyCollection()))
                    .thenReturn(List.of(turnoExistente(50L)));

            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                        assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                        assertThat(e.getMessage()).contains("barbero ya tiene");
                    });
            verify(turnoRepository, never()).save(any());
        }

        @Test
        @DisplayName("devuelve 409 si el cliente ya tiene otro turno a esa hora")
        void cruceConCliente() {
            when(turnoRepository.findSolapadosCliente(eq(10L), eq(MANANA), any(), any(), anyCollection()))
                    .thenReturn(List.of(turnoExistente(51L)));

            assertThatThrownBy(() -> service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                        assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                        assertThat(e.getMessage()).contains("cliente ya tiene");
                    });
        }

        @Test
        @DisplayName("bloquea al barbero y luego al cliente antes de comprobar cruces (evita doble reserva)")
        void bloqueaAntesDeValidarCruces() {
            service.crear(solicitud(10L, 1L, MANANA, "10:00"), ADMIN);

            InOrder orden = inOrder(barberoRepository, clienteRepository, turnoRepository);
            orden.verify(barberoRepository).findByIdParaActualizar(1L);
            orden.verify(clienteRepository).findByIdParaActualizar(10L);
            orden.verify(turnoRepository).findSolapadosBarbero(eq(1L), any(), any(), any(), anyCollection());
            orden.verify(turnoRepository).save(any(Turno.class));
        }

        @Test
        @DisplayName("informa si el barbero, el servicio o el cliente no existen")
        void recursosInexistentes() {
            assertThatThrownBy(() -> service.crear(solicitud(10L, 77L, MANANA, "10:00"), ADMIN))
                    .isInstanceOf(RecursoNoEncontradoException.class).hasMessageContaining("Barbero");
            assertThatThrownBy(() -> service.crear(solicitud(77L, 1L, MANANA, "10:00"), ADMIN))
                    .isInstanceOf(RecursoNoEncontradoException.class).hasMessageContaining("Cliente");
        }
    }

    // ------------------------------------------------------------------ estados

    @Nested
    @DisplayName("Cambiar el estado")
    class CambiarEstado {

        @Test
        @DisplayName("un cliente solo puede cancelar")
        void clienteSoloCancela() {
            stubTurno(turno(1L, 10L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.CONFIRMADO, CLIENTE_10))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("un cliente no puede tocar turnos de otro cliente")
        void clienteNoTocaTurnoAjeno() {
            stubTurno(turno(1L, 99L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.CANCELADO, CLIENTE_10))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("un cliente puede cancelar con más de 2 horas de anticipación")
        void clienteCancelaConAnticipacion() {
            stubTurno(turno(1L, 10L, barbero1, HOY, "13:00", EstadoTurno.CONFIRMADO));

            assertThat(service.cambiarEstado(1L, EstadoTurno.CANCELADO, CLIENTE_10).estado())
                    .isEqualTo(EstadoTurno.CANCELADO);
        }

        @Test
        @DisplayName("un cliente no puede cancelar con menos de 2 horas")
        void clienteNoCancelaTarde() {
            stubTurno(turno(1L, 10L, barbero1, HOY, "11:30", EstadoTurno.CONFIRMADO));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.CANCELADO, CLIENTE_10))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("2 horas");
        }

        @Test
        @DisplayName("el personal sí puede cancelar a última hora")
        void personalCancelaTarde() {
            stubTurno(turno(1L, 10L, barbero1, HOY, "10:30", EstadoTurno.CONFIRMADO));

            assertThat(service.cambiarEstado(1L, EstadoTurno.CANCELADO, BARBERO_1).estado())
                    .isEqualTo(EstadoTurno.CANCELADO);
        }

        @Test
        @DisplayName("rechaza transiciones que el flujo no permite")
        void transicionInvalida() {
            stubTurno(turno(1L, 10L, barbero1, HOY, "08:00", EstadoTurno.COMPLETADO));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.CONFIRMADO, ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("No se puede cambiar");
        }

        @Test
        @DisplayName("no se puede completar un turno que aún no empieza")
        void noCompletaTurnoFuturo() {
            stubTurno(turno(1L, 10L, barbero1, MANANA, "10:00", EstadoTurno.CONFIRMADO));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.COMPLETADO, ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("aún no ha comenzado");
        }

        @Test
        @DisplayName("tampoco se marca como no asistió un turno futuro")
        void noMarcaNoAsistioFuturo() {
            stubTurno(turno(1L, 10L, barbero1, MANANA, "10:00", EstadoTurno.CONFIRMADO));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.NO_ASISTIO, ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("aún no ha comenzado");
        }

        @Test
        @DisplayName("un barbero completa un turno propio que ya empezó")
        void barberoCompletaTurnoPropio() {
            stubTurno(turno(1L, 10L, barbero1, HOY, "09:00", EstadoTurno.CONFIRMADO));

            assertThat(service.cambiarEstado(1L, EstadoTurno.COMPLETADO, BARBERO_1).estado())
                    .isEqualTo(EstadoTurno.COMPLETADO);
        }

        @Test
        @DisplayName("un barbero NO puede cambiar el estado de un turno de otro barbero")
        void barberoNoCambiaEstadoAjeno() {
            stubTurno(turno(1L, 10L, barbero2, HOY, "09:00", EstadoTurno.CONFIRMADO));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.COMPLETADO, BARBERO_1))
                    .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                        assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                        assertThat(e.getMessage()).contains("propios turnos");
                    });
        }

        @Test
        @DisplayName("un barbero sin ficha asociada no puede modificar ningún turno")
        void barberoSinReferencia() {
            stubTurno(turno(1L, 10L, barbero1, HOY, "09:00", EstadoTurno.CONFIRMADO));

            assertThatThrownBy(() -> service.cambiarEstado(1L, EstadoTurno.COMPLETADO, new UsuarioActual("BARBERO", null)))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("el administrador y las llamadas internas gestionan cualquier turno")
        void adminGestionaTodo() {
            stubTurno(turno(1L, 10L, barbero2, HOY, "09:00", EstadoTurno.CONFIRMADO));
            assertThat(service.cambiarEstado(1L, EstadoTurno.COMPLETADO, ADMIN).estado()).isEqualTo(EstadoTurno.COMPLETADO);

            stubTurno(turno(2L, 10L, barbero2, HOY, "09:00", EstadoTurno.CONFIRMADO));
            assertThat(service.cambiarEstado(2L, EstadoTurno.NO_ASISTIO, INTERNO).estado()).isEqualTo(EstadoTurno.NO_ASISTIO);
        }

        @Test
        @DisplayName("informa si el turno no existe")
        void turnoInexistente() {
            when(turnoRepository.findById(404L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.cambiarEstado(404L, EstadoTurno.CANCELADO, ADMIN))
                    .isInstanceOf(RecursoNoEncontradoException.class);
        }
    }

    // ------------------------------------------------------------------ actualizar / consultar / eliminar

    @Nested
    @DisplayName("Editar, consultar y eliminar")
    class EditarConsultarEliminar {

        @Test
        @DisplayName("un barbero edita su propio turno sin chocar consigo mismo")
        void barberoEditaPropio() {
            Turno existente = turno(5L, 10L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE);
            stubTurno(existente);
            when(turnoRepository.findSolapadosBarbero(eq(1L), eq(MANANA), any(), any(), anyCollection()))
                    .thenReturn(List.of(existente)); // el propio turno no cuenta como cruce

            var respuesta = service.actualizar(5L, solicitud(null, 1L, MANANA, "10:30"), BARBERO_1);

            assertThat(respuesta.horaInicio()).isEqualTo(LocalTime.of(10, 30));
            assertThat(respuesta.horaFin()).isEqualTo(LocalTime.of(11, 15));
        }

        @Test
        @DisplayName("un barbero NO puede editar un turno ajeno")
        void barberoNoEditaAjeno() {
            stubTurno(turno(5L, 10L, barbero2, MANANA, "10:00", EstadoTurno.PENDIENTE));

            assertThatThrownBy(() -> service.actualizar(5L, solicitud(null, 2L, MANANA, "11:00"), BARBERO_1))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        }

        @Test
        @DisplayName("un barbero NO puede reasignar su turno a otro barbero")
        void barberoNoReasigna() {
            stubTurno(turno(5L, 10L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE));

            assertThatThrownBy(() -> service.actualizar(5L, solicitud(null, 2L, MANANA, "10:00"), BARBERO_1))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("reasignar");
        }

        @Test
        @DisplayName("el administrador sí puede reasignar un turno")
        void adminReasigna() {
            stubTurno(turno(5L, 10L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE));

            assertThat(service.actualizar(5L, solicitud(null, 2L, MANANA, "10:00"), ADMIN).barberoId()).isEqualTo(2L);
        }

        @Test
        @DisplayName("solo se modifican turnos pendientes o confirmados")
        void soloTurnosActivos() {
            stubTurno(turno(5L, 10L, barbero1, MANANA, "10:00", EstadoTurno.COMPLETADO));

            assertThatThrownBy(() -> service.actualizar(5L, solicitud(null, 1L, MANANA, "11:00"), ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("pendientes o confirmados");
        }

        @Test
        @DisplayName("si el servicio no cambia, el turno conserva el precio con el que se reservó")
        void precioSeConservaSiNoCambiaElServicio() {
            Turno existente = turno(5L, 10L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE);
            existente.setPrecio(new BigDecimal("25000")); // precio con el que se reservó
            stubTurno(existente);

            var respuesta = service.actualizar(5L, solicitud(null, 1L, MANANA, "11:00"), ADMIN);

            assertThat(respuesta.precio()).isEqualByComparingTo("25000");
        }

        @Test
        @DisplayName("un cliente no consulta turnos de otro cliente, pero un barbero ve toda la agenda")
        void consultaSegunRol() {
            stubTurno(turno(7L, 99L, barbero2, MANANA, "10:00", EstadoTurno.PENDIENTE));

            assertThatThrownBy(() -> service.obtener(7L, CLIENTE_10))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
            assertThat(service.obtener(7L, BARBERO_1).id()).isEqualTo(7L);
        }

        @Test
        @DisplayName("solo el administrador elimina turnos")
        void soloAdminElimina() {
            Turno t = turno(8L, 10L, barbero1, MANANA, "10:00", EstadoTurno.PENDIENTE);
            stubTurno(t);

            assertThatThrownBy(() -> service.eliminar(8L, BARBERO_1)).isInstanceOf(ReglaNegocioException.class);
            assertThatThrownBy(() -> service.eliminar(8L, CLIENTE_10)).isInstanceOf(ReglaNegocioException.class);
            verify(turnoRepository, never()).delete(any(Turno.class));

            service.eliminar(8L, ADMIN);
            verify(turnoRepository).delete(t);
        }
    }

    // ------------------------------------------------------------------ disponibilidad

    @Nested
    @DisplayName("Disponibilidad")
    class Disponibilidad {

        @Test
        @DisplayName("lista los huecos libres respetando la duración y los turnos ocupados")
        void huecosLibres() {
            fade.setDuracionMinutos(60);
            when(horarioRepository.findByBarberoIdAndDiaSemana(1L, MANANA.getDayOfWeek()))
                    .thenReturn(Optional.of(horario("09:00", "12:00")));
            when(turnoRepository.findByBarberoIdAndFechaAndEstadoIn(eq(1L), eq(MANANA), anyCollection()))
                    .thenReturn(List.of(turnoConHoras("10:00", "11:00")));

            var disp = service.disponibilidad(1L, MANANA, 2L);

            // 09:00 termina justo cuando empieza el ocupado; 11:00 termina al cierre; los demás se cruzan
            assertThat(disp.horas()).containsExactly(LocalTime.of(9, 0), LocalTime.of(11, 0));
            assertThat(disp.duracionMinutos()).isEqualTo(60);
        }

        @Test
        @DisplayName("hoy solo ofrece horas posteriores a la actual")
        void hoyExcluyeHorasPasadas() {
            fade.setDuracionMinutos(30);
            when(horarioRepository.findByBarberoIdAndDiaSemana(1L, HOY.getDayOfWeek()))
                    .thenReturn(Optional.of(horario("08:00", "12:00")));
            when(turnoRepository.findByBarberoIdAndFechaAndEstadoIn(anyLong(), any(), anyCollection())).thenReturn(List.of());

            assertThat(service.disponibilidad(1L, HOY, 2L).horas())
                    .containsExactly(LocalTime.of(10, 30), LocalTime.of(11, 0), LocalTime.of(11, 30));
        }

        @Test
        @DisplayName("no ofrece nada en fechas pasadas ni cuando el barbero no trabaja")
        void sinHuecos() {
            assertThat(service.disponibilidad(1L, HOY.minusDays(1), 2L).horas()).isEmpty();

            when(horarioRepository.findByBarberoIdAndDiaSemana(anyLong(), any())).thenReturn(Optional.empty());
            assertThat(service.disponibilidad(1L, MANANA, 2L).horas()).isEmpty();
        }

        @Test
        @DisplayName("no ofrece nada si el barbero o el servicio están inactivos")
        void inactivos() {
            barbero1.setActivo(false);
            assertThat(service.disponibilidad(1L, MANANA, 2L).horas()).isEmpty();

            barbero1.setActivo(true);
            fade.setActivo(false);
            assertThat(service.disponibilidad(1L, MANANA, 2L).horas()).isEmpty();
        }
    }

    // ------------------------------------------------------------------ ventas

    @Nested
    @DisplayName("Venta de productos en un turno")
    class Ventas {

        private final TurnoDto.VentaProducto venta = new TurnoDto.VentaProducto(4L, 2);

        @Test
        @DisplayName("registra la salida en inventario asociada al turno")
        void delegaEnInventario() {
            stubTurno(turno(3L, 10L, barbero1, HOY, "09:00", EstadoTurno.CONFIRMADO));
            var esperado = new MovimientoDto.Response(1L, 4L, "Aceite", "SALIDA", 2, BigDecimal.TEN, BigDecimal.TEN,
                    null, "Venta en turno #3", 3L);
            when(inventarioClient.registrarMovimiento(eq(4L), any())).thenReturn(esperado);

            assertThat(service.venderProducto(3L, venta, BARBERO_1)).isSameAs(esperado);
            verify(inventarioClient).registrarMovimiento(4L,
                    new MovimientoDto.Request("SALIDA", 2, "Venta en turno #3", 3L));
        }

        @Test
        @DisplayName("un cliente no puede registrar ventas")
        void clienteNoVende() {
            assertThatThrownBy(() -> service.venderProducto(3L, venta, CLIENTE_10))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
            verify(inventarioClient, never()).registrarMovimiento(anyLong(), any());
        }

        @Test
        @DisplayName("un barbero no registra ventas en el turno de otro barbero")
        void barberoNoVendeEnAjeno() {
            stubTurno(turno(3L, 10L, barbero2, HOY, "09:00", EstadoTurno.CONFIRMADO));

            assertThatThrownBy(() -> service.venderProducto(3L, venta, BARBERO_1))
                    .isInstanceOfSatisfying(ReglaNegocioException.class,
                            e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
            verify(inventarioClient, never()).registrarMovimiento(anyLong(), any());
        }

        @Test
        @DisplayName("no se vende en turnos cancelados ni en los que el cliente no asistió")
        void noVendeEnTurnosCerrados() {
            stubTurno(turno(3L, 10L, barbero1, HOY, "09:00", EstadoTurno.CANCELADO));
            assertThatThrownBy(() -> service.venderProducto(3L, venta, ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("CANCELADO");

            stubTurno(turno(4L, 10L, barbero1, HOY, "09:00", EstadoTurno.NO_ASISTIO));
            assertThatThrownBy(() -> service.venderProducto(4L, venta, ADMIN))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("NO_ASISTIO");
            verify(inventarioClient, never()).registrarMovimiento(anyLong(), any());
        }

        @Test
        @DisplayName("el cliente consulta los productos de su turno, pero no los de otro")
        void consultaProductos() {
            stubTurno(turno(3L, 10L, barbero1, HOY, "09:00", EstadoTurno.COMPLETADO));
            stubTurno(turno(4L, 99L, barbero1, HOY, "09:00", EstadoTurno.COMPLETADO));
            when(inventarioClient.movimientosPorTurno(3L)).thenReturn(List.of());

            assertThat(service.productosVendidos(3L, CLIENTE_10)).isEmpty();
            assertThatThrownBy(() -> service.productosVendidos(4L, CLIENTE_10)).isInstanceOf(ReglaNegocioException.class);
        }
    }

    // ------------------------------------------------------------------ utilidades

    private void stubTurno(Turno turno) {
        when(turnoRepository.findById(turno.getId())).thenReturn(Optional.of(turno));
    }

    private TurnoDto.Request solicitud(Long clienteId, Long barberoId, LocalDate fecha, String hora) {
        return new TurnoDto.Request(clienteId, barberoId, 2L, fecha, LocalTime.parse(hora), null);
    }

    private Cliente cliente(Long id) {
        Cliente c = new Cliente();
        c.setId(id);
        c.setNombres("Cliente");
        c.setApellidos("N" + id);
        c.setTelefono("3000000000");
        c.setEmail("c" + id + "@mail.com");
        return c;
    }

    private Barbero barbero(Long id, boolean activo) {
        Barbero b = new Barbero();
        b.setId(id);
        b.setNombres("Barbero");
        b.setApellidos("N" + id);
        b.setTelefono("3000000000");
        b.setEmail("b" + id + "@mail.com");
        b.setActivo(activo);
        return b;
    }

    private Servicio servicio(Long id, int minutos, boolean activo) {
        Servicio s = new Servicio();
        s.setId(id);
        s.setNombre("Servicio " + id);
        s.setPrecio(new BigDecimal("30000"));
        s.setDuracionMinutos(minutos);
        s.setActivo(activo);
        return s;
    }

    private HorarioBarbero horario(String inicio, String fin) {
        HorarioBarbero h = new HorarioBarbero();
        h.setHoraInicio(LocalTime.parse(inicio));
        h.setHoraFin(LocalTime.parse(fin));
        return h;
    }

    /** Turno de 45 minutos (el servicio "fade"). */
    private Turno turno(Long id, Long clienteId, Barbero barbero, LocalDate fecha, String inicio, EstadoTurno estado) {
        Turno t = new Turno();
        t.setId(id);
        t.setCliente(cliente(clienteId));
        t.setBarbero(barbero);
        t.setServicio(fade);
        t.setFecha(fecha);
        t.setHoraInicio(LocalTime.parse(inicio));
        t.setHoraFin(LocalTime.parse(inicio).plusMinutes(45));
        t.setEstado(estado);
        t.setPrecio(fade.getPrecio());
        return t;
    }

    private Turno turnoExistente(Long id) {
        return turno(id, 77L, barbero1, MANANA, "10:00", EstadoTurno.CONFIRMADO);
    }

    private Turno turnoConHoras(String inicio, String fin) {
        Turno t = turno(60L, 77L, barbero1, MANANA, inicio, EstadoTurno.CONFIRMADO);
        t.setHoraFin(LocalTime.parse(fin));
        return t;
    }
}
