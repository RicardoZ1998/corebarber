package com.corebarber.turnos.service;

import com.corebarber.turnos.dto.BarberoDto;
import com.corebarber.turnos.dto.ClienteDto;
import com.corebarber.turnos.dto.HorarioDto;
import com.corebarber.turnos.dto.ServicioDto;
import com.corebarber.turnos.entity.Barbero;
import com.corebarber.turnos.entity.Cliente;
import com.corebarber.turnos.entity.HorarioBarbero;
import com.corebarber.turnos.entity.Servicio;
import com.corebarber.turnos.exception.RecursoNoEncontradoException;
import com.corebarber.turnos.exception.ReglaNegocioException;
import com.corebarber.turnos.repository.BarberoRepository;
import com.corebarber.turnos.repository.ClienteRepository;
import com.corebarber.turnos.repository.HorarioBarberoRepository;
import com.corebarber.turnos.repository.ServicioRepository;
import com.corebarber.turnos.repository.TurnoRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Reglas de los CRUD de clientes, barberos (con horarios) y servicios. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CatalogosServiceTest {

    private static void esConflicto(Throwable e) {
        assertThat(e).isInstanceOfSatisfying(ReglaNegocioException.class,
                r -> assertThat(r.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    // ------------------------------------------------------------------ clientes

    @Nested
    @DisplayName("ClienteService")
    class Clientes {
        @Mock TurnoRepository turnoRepository;
        @Mock ClienteRepository clienteRepository;
        @InjectMocks ClienteService service;

        ClienteDto.Request solicitud(String email) {
            return new ClienteDto.Request("  Santiago ", "Gómez", "3101112233", email, null);
        }

        @Test
        @DisplayName("crea un cliente normalizando espacios y pasando el email a minúsculas")
        void crea() {
            when(clienteRepository.existsByEmailIgnoreCase("SANTI@MAIL.COM")).thenReturn(false);
            when(clienteRepository.save(any(Cliente.class))).thenAnswer(inv -> inv.getArgument(0));

            var r = service.crear(solicitud("SANTI@MAIL.COM"));

            assertThat(r.nombres()).isEqualTo("Santiago");
            assertThat(r.email()).isEqualTo("santi@mail.com");
            assertThat(r.nombreCompleto()).isEqualTo("Santiago Gómez");
        }

        @Test
        @DisplayName("rechaza un email repetido (409)")
        void emailDuplicado() {
            when(clienteRepository.existsByEmailIgnoreCase("santi@mail.com")).thenReturn(true);

            assertThatThrownBy(() -> service.crear(solicitud("santi@mail.com"))).satisfies(CatalogosServiceTest::esConflicto);
            verify(clienteRepository, never()).save(any());
        }

        @Test
        @DisplayName("al actualizar, el email puede repetirse solo consigo mismo")
        void actualizaEmailDeOtro() {
            Cliente existente = new Cliente();
            existente.setId(1L);
            when(clienteRepository.findById(1L)).thenReturn(Optional.of(existente));
            when(clienteRepository.existsByEmailIgnoreCaseAndIdNot("otro@mail.com", 1L)).thenReturn(true);

            assertThatThrownBy(() -> service.actualizar(1L, solicitud("otro@mail.com")))
                    .satisfies(CatalogosServiceTest::esConflicto);
        }

        @Test
        @DisplayName("no elimina clientes con turnos registrados")
        void noEliminaConTurnos() {
            when(clienteRepository.findById(1L)).thenReturn(Optional.of(new Cliente()));
            when(turnoRepository.existsByClienteId(1L)).thenReturn(true);

            assertThatThrownBy(() -> service.eliminar(1L)).satisfies(CatalogosServiceTest::esConflicto);
            verify(clienteRepository, never()).delete(any());
        }

        @Test
        @DisplayName("elimina clientes sin turnos y avisa si no existen")
        void eliminaOFalla() {
            Cliente c = new Cliente();
            when(clienteRepository.findById(1L)).thenReturn(Optional.of(c));
            when(turnoRepository.existsByClienteId(1L)).thenReturn(false);
            service.eliminar(1L);
            verify(clienteRepository).delete(c);

            when(clienteRepository.findById(2L)).thenReturn(Optional.empty());
            assertThatThrownBy(() -> service.obtener(2L)).isInstanceOf(RecursoNoEncontradoException.class);
        }

        @Test
        @DisplayName("sin texto de búsqueda lista todos; con texto usa la consulta de búsqueda")
        void buscar() {
            when(clienteRepository.findAll(any(org.springframework.data.domain.Sort.class))).thenReturn(List.of());
            when(clienteRepository.buscar("gom")).thenReturn(List.of());

            service.listar(null);
            service.listar("  ");
            service.listar(" gom ");

            verify(clienteRepository, org.mockito.Mockito.times(2)).findAll(any(org.springframework.data.domain.Sort.class));
            verify(clienteRepository).buscar("gom");
        }
    }

    // ------------------------------------------------------------------ barberos

    @Nested
    @DisplayName("BarberoService")
    class Barberos {
        @Mock TurnoRepository turnoRepository;
        @Mock BarberoRepository barberoRepository;
        @Mock HorarioBarberoRepository horarioRepository;
        @InjectMocks BarberoService service;

        Barbero barbero = barberoConId(1L);

        Barbero barberoConId(Long id) {
            Barbero b = new Barbero();
            b.setId(id);
            return b;
        }

        BarberoDto.Request solicitud(String email) {
            return new BarberoDto.Request("Andrés", "Restrepo", "3001234567", email, "Fades", 8, null);
        }

        @Test
        @DisplayName("crea un barbero activo por defecto")
        void creaActivo() {
            when(barberoRepository.save(any(Barbero.class))).thenAnswer(inv -> inv.getArgument(0));

            assertThat(service.crear(solicitud("a@corebarber.com")).activo()).isTrue();
        }

        @Test
        @DisplayName("rechaza un email repetido (409)")
        void emailDuplicado() {
            when(barberoRepository.existsByEmailIgnoreCase("a@corebarber.com")).thenReturn(true);

            assertThatThrownBy(() -> service.crear(solicitud("a@corebarber.com"))).satisfies(CatalogosServiceTest::esConflicto);
        }

        @Test
        @DisplayName("no elimina barberos con turnos (se sugiere desactivarlos)")
        void noEliminaConTurnos() {
            when(barberoRepository.findById(1L)).thenReturn(Optional.of(barbero));
            when(turnoRepository.existsByBarberoId(1L)).thenReturn(true);

            assertThatThrownBy(() -> service.eliminar(1L)).satisfies(CatalogosServiceTest::esConflicto)
                    .hasMessageContaining("desactivarlo");
        }

        @Test
        @DisplayName("crea un horario por día y rechaza un segundo horario el mismo día")
        void horarioPorDia() {
            when(barberoRepository.findById(1L)).thenReturn(Optional.of(barbero));
            when(horarioRepository.save(any(HorarioBarbero.class))).thenAnswer(inv -> inv.getArgument(0));
            var lunes = new HorarioDto.Request(DayOfWeek.MONDAY, LocalTime.of(9, 0), LocalTime.of(17, 0));

            when(horarioRepository.findByBarberoIdAndDiaSemana(1L, DayOfWeek.MONDAY)).thenReturn(Optional.empty());
            assertThat(service.crearHorario(1L, lunes).diaSemana()).isEqualTo(DayOfWeek.MONDAY);
            assertThat(barbero.getHorarios()).hasSize(1);

            when(horarioRepository.findByBarberoIdAndDiaSemana(1L, DayOfWeek.MONDAY))
                    .thenReturn(Optional.of(new HorarioBarbero()));
            assertThatThrownBy(() -> service.crearHorario(1L, lunes)).satisfies(CatalogosServiceTest::esConflicto);
        }

        @Test
        @DisplayName("el horario debe terminar después de empezar")
        void rangoInvalido() {
            when(barberoRepository.findById(1L)).thenReturn(Optional.of(barbero));
            var invertido = new HorarioDto.Request(DayOfWeek.TUESDAY, LocalTime.of(18, 0), LocalTime.of(9, 0));
            var igual = new HorarioDto.Request(DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(9, 0));

            assertThatThrownBy(() -> service.crearHorario(1L, invertido))
                    .isInstanceOf(ReglaNegocioException.class).hasMessageContaining("posterior");
            assertThatThrownBy(() -> service.crearHorario(1L, igual)).isInstanceOf(ReglaNegocioException.class);
        }

        @Test
        @DisplayName("al actualizar un horario no choca consigo mismo, pero sí con otro del mismo día")
        void actualizaHorario() {
            HorarioBarbero propio = new HorarioBarbero();
            propio.setId(5L);
            propio.setBarbero(barbero);
            when(horarioRepository.findByIdAndBarberoId(5L, 1L)).thenReturn(Optional.of(propio));
            var peticion = new HorarioDto.Request(DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(16, 0));

            when(horarioRepository.findByBarberoIdAndDiaSemana(1L, DayOfWeek.MONDAY)).thenReturn(Optional.of(propio));
            assertThat(service.actualizarHorario(1L, 5L, peticion).horaInicio()).isEqualTo(LocalTime.of(8, 0));

            HorarioBarbero otro = new HorarioBarbero();
            otro.setId(6L);
            when(horarioRepository.findByBarberoIdAndDiaSemana(1L, DayOfWeek.MONDAY)).thenReturn(Optional.of(otro));
            assertThatThrownBy(() -> service.actualizarHorario(1L, 5L, peticion)).satisfies(CatalogosServiceTest::esConflicto);
        }

        @Test
        @DisplayName("un horario que no es del barbero indicado no existe")
        void horarioAjeno() {
            when(horarioRepository.findByIdAndBarberoId(5L, 2L)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.eliminarHorario(2L, 5L)).isInstanceOf(RecursoNoEncontradoException.class);
        }
    }

    // ------------------------------------------------------------------ servicios

    @Nested
    @DisplayName("ServicioService")
    class Servicios {
        @Mock TurnoRepository turnoRepository;
        @Mock ServicioRepository servicioRepository;
        @InjectMocks ServicioService service;

        ServicioDto.Request solicitud(String nombre) {
            return new ServicioDto.Request(nombre, "desc", new BigDecimal("25000"), 30, null);
        }

        @Test
        @DisplayName("crea un servicio activo por defecto")
        void creaActivo() {
            when(servicioRepository.save(any(Servicio.class))).thenAnswer(inv -> inv.getArgument(0));

            var r = service.crear(solicitud("Corte clásico"));

            assertThat(r.activo()).isTrue();
            assertThat(r.precio()).isEqualByComparingTo("25000");
        }

        @Test
        @DisplayName("rechaza un nombre repetido (409)")
        void nombreDuplicado() {
            when(servicioRepository.existsByNombreIgnoreCase("Corte clásico")).thenReturn(true);

            assertThatThrownBy(() -> service.crear(solicitud("Corte clásico"))).satisfies(CatalogosServiceTest::esConflicto);
        }

        @Test
        @DisplayName("no elimina servicios que tienen turnos")
        void noEliminaConTurnos() {
            when(servicioRepository.findById(1L)).thenReturn(Optional.of(new Servicio()));
            when(turnoRepository.existsByServicioId(1L)).thenReturn(true);

            assertThatThrownBy(() -> service.eliminar(1L)).satisfies(CatalogosServiceTest::esConflicto);
            verify(servicioRepository, never()).delete(any());
        }

        @Test
        @DisplayName("puede desactivar un servicio al actualizarlo")
        void desactiva() {
            Servicio s = new Servicio();
            s.setId(1L);
            s.setActivo(true);
            when(servicioRepository.findById(1L)).thenReturn(Optional.of(s));

            var r = service.actualizar(1L, new ServicioDto.Request("Corte", null, new BigDecimal("1000"), 30, false));

            assertThat(r.activo()).isFalse();
        }
    }
}
