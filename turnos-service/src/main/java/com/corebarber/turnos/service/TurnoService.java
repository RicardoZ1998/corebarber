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
import com.corebarber.turnos.mapper.TurnosMapper;
import com.corebarber.turnos.repository.BarberoRepository;
import com.corebarber.turnos.repository.ClienteRepository;
import com.corebarber.turnos.repository.HorarioBarberoRepository;
import com.corebarber.turnos.repository.ServicioRepository;
import com.corebarber.turnos.repository.TurnoRepository;
import com.corebarber.turnos.repository.TurnoSpecs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Transactional
public class TurnoService {

    private static final Locale ES = Locale.of("es", "CO");

    private final TurnoRepository turnoRepository;
    private final ClienteRepository clienteRepository;
    private final BarberoRepository barberoRepository;
    private final ServicioRepository servicioRepository;
    private final HorarioBarberoRepository horarioRepository;
    private final InventarioClient inventarioClient;
    private final Clock clock;
    private final int intervaloMinutos;
    private final int horasMinimasCancelacion;

    public TurnoService(TurnoRepository turnoRepository,
                        ClienteRepository clienteRepository,
                        BarberoRepository barberoRepository,
                        ServicioRepository servicioRepository,
                        HorarioBarberoRepository horarioRepository,
                        InventarioClient inventarioClient,
                        Clock clock,
                        @Value("${turnos.intervalo-minutos:30}") int intervaloMinutos,
                        @Value("${turnos.horas-minimas-cancelacion:2}") int horasMinimasCancelacion) {
        this.turnoRepository = turnoRepository;
        this.clienteRepository = clienteRepository;
        this.barberoRepository = barberoRepository;
        this.servicioRepository = servicioRepository;
        this.horarioRepository = horarioRepository;
        this.inventarioClient = inventarioClient;
        this.clock = clock;
        this.intervaloMinutos = intervaloMinutos;
        this.horasMinimasCancelacion = horasMinimasCancelacion;
    }

    @Transactional(readOnly = true)
    public List<TurnoDto.Response> listar(LocalDate fecha, Long barberoId, Long clienteId, EstadoTurno estado,
                                          UsuarioActual usuario) {
        if (usuario.esCliente()) {
            clienteId = referenciaCliente(usuario);
        }
        Sort orden = Sort.by(Sort.Direction.DESC, "fecha").and(Sort.by(Sort.Direction.ASC, "horaInicio"));
        return turnoRepository.findAll(TurnoSpecs.filtrar(fecha, barberoId, clienteId, estado), orden).stream()
                .map(TurnosMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public TurnoDto.Response obtener(Long id, UsuarioActual usuario) {
        Turno turno = buscar(id);
        verificarPropietario(turno, usuario);
        return TurnosMapper.toResponse(turno);
    }

    public TurnoDto.Response crear(TurnoDto.Request request, UsuarioActual usuario) {
        Long clienteId = usuario.esCliente() ? referenciaCliente(usuario) : request.clienteId();
        if (clienteId == null) {
            throw new ReglaNegocioException("El cliente es obligatorio");
        }
        Turno turno = new Turno();
        turno.setCliente(buscarCliente(clienteId));
        asignarDatos(turno, request);
        validarAgenda(turno);
        return TurnosMapper.toResponse(turnoRepository.save(turno));
    }

    public TurnoDto.Response actualizar(Long id, TurnoDto.Request request, UsuarioActual usuario) {
        Turno turno = buscar(id);
        verificarPropietario(turno, usuario);
        verificarGestion(turno, usuario);
        if (usuario.esBarbero() && !request.barberoId().equals(usuario.referenciaId())) {
            throw ReglaNegocioException.prohibido("Un barbero no puede reasignar sus turnos a otro barbero");
        }
        if (!EstadoTurno.ACTIVOS.contains(turno.getEstado())) {
            throw new ReglaNegocioException("Solo se pueden modificar turnos pendientes o confirmados");
        }
        if (!usuario.esCliente() && request.clienteId() != null) {
            turno.setCliente(buscarCliente(request.clienteId()));
        }
        asignarDatos(turno, request);
        validarAgenda(turno);
        return TurnosMapper.toResponse(turno);
    }

    public TurnoDto.Response cambiarEstado(Long id, EstadoTurno nuevo, UsuarioActual usuario) {
        Turno turno = buscar(id);
        verificarPropietario(turno, usuario);
        verificarGestion(turno, usuario);

        if (usuario.esCliente() && nuevo != EstadoTurno.CANCELADO) {
            throw ReglaNegocioException.prohibido("Un cliente solo puede cancelar sus turnos");
        }
        if (!turno.getEstado().puedeCambiarA(nuevo)) {
            throw new ReglaNegocioException(
                    "No se puede cambiar un turno de " + turno.getEstado() + " a " + nuevo);
        }

        LocalDateTime inicio = LocalDateTime.of(turno.getFecha(), turno.getHoraInicio());
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (nuevo == EstadoTurno.CANCELADO && usuario.esCliente()
                && ahora.plusHours(horasMinimasCancelacion).isAfter(inicio)) {
            throw new ReglaNegocioException("Los turnos solo se pueden cancelar con al menos "
                    + horasMinimasCancelacion + " horas de anticipación");
        }
        if ((nuevo == EstadoTurno.COMPLETADO || nuevo == EstadoTurno.NO_ASISTIO) && inicio.isAfter(ahora)) {
            throw new ReglaNegocioException("No se puede marcar como " + nuevo + " un turno que aún no ha comenzado");
        }

        turno.setEstado(nuevo);
        return TurnosMapper.toResponse(turno);
    }

    public void eliminar(Long id, UsuarioActual usuario) {
        if (!usuario.esAdminOInterno()) {
            throw ReglaNegocioException.prohibido("Solo el administrador puede eliminar turnos");
        }
        turnoRepository.delete(buscar(id));
    }

    @Transactional(readOnly = true)
    public TurnoDto.Disponibilidad disponibilidad(Long barberoId, LocalDate fecha, Long servicioId) {
        Barbero barbero = buscarBarbero(barberoId);
        Servicio servicio = buscarServicio(servicioId);
        int duracion = servicio.getDuracionMinutos();
        List<LocalTime> horas = new ArrayList<>();

        LocalDateTime ahora = LocalDateTime.now(clock);
        HorarioBarbero horario = horarioRepository.findByBarberoIdAndDiaSemana(barberoId, fecha.getDayOfWeek())
                .orElse(null);

        if (barbero.isActivo() && servicio.isActivo() && horario != null && !fecha.isBefore(ahora.toLocalDate())) {
            List<Turno> ocupados = turnoRepository.findByBarberoIdAndFechaAndEstadoIn(
                    barberoId, fecha, EstadoTurno.ACTIVOS);
            LocalTime hora = horario.getHoraInicio();
            while (true) {
                LocalTime fin = hora.plusMinutes(duracion);
                if (fin.isBefore(hora) || fin.isAfter(horario.getHoraFin())) {
                    break;
                }
                boolean futuro = fecha.isAfter(ahora.toLocalDate()) || hora.isAfter(ahora.toLocalTime());
                LocalTime inicioSlot = hora;
                boolean libre = ocupados.stream()
                        .noneMatch(t -> t.getHoraInicio().isBefore(fin) && t.getHoraFin().isAfter(inicioSlot));
                if (futuro && libre) {
                    horas.add(hora);
                }
                LocalTime siguiente = hora.plusMinutes(intervaloMinutos);
                if (siguiente.isBefore(hora)) {
                    break;
                }
                hora = siguiente;
            }
        }
        return new TurnoDto.Disponibilidad(barberoId, fecha, servicioId, duracion, horas);
    }

    public MovimientoDto.Response venderProducto(Long id, TurnoDto.VentaProducto request, UsuarioActual usuario) {
        if (usuario.esCliente()) {
            throw ReglaNegocioException.prohibido("Solo el personal de la barbería puede registrar ventas");
        }
        Turno turno = buscar(id);
        verificarGestion(turno, usuario);
        if (turno.getEstado() == EstadoTurno.CANCELADO || turno.getEstado() == EstadoTurno.NO_ASISTIO) {
            throw new ReglaNegocioException("No se pueden registrar ventas en un turno " + turno.getEstado());
        }
        return inventarioClient.registrarMovimiento(request.productoId(),
                new MovimientoDto.Request("SALIDA", request.cantidad(), "Venta en turno #" + id, id));
    }

    @Transactional(readOnly = true)
    public List<MovimientoDto.Response> productosVendidos(Long id, UsuarioActual usuario) {
        Turno turno = buscar(id);
        verificarPropietario(turno, usuario);
        return inventarioClient.movimientosPorTurno(id);
    }

    // ----- Reglas de negocio -----

    private void asignarDatos(Turno turno, TurnoDto.Request request) {
        Servicio servicio = buscarServicio(request.servicioId());
        if (turno.getServicio() == null || !turno.getServicio().getId().equals(servicio.getId())) {
            turno.setPrecio(servicio.getPrecio());
        }
        turno.setServicio(servicio);
        turno.setBarbero(buscarBarbero(request.barberoId()));
        turno.setFecha(request.fecha());
        turno.setHoraInicio(request.horaInicio().withSecond(0).withNano(0));
        turno.setObservaciones(request.observaciones());
    }

    private void validarAgenda(Turno turno) {
        Barbero barbero = turno.getBarbero();
        Servicio servicio = turno.getServicio();
        LocalDate fecha = turno.getFecha();
        LocalTime inicio = turno.getHoraInicio();
        LocalTime fin = inicio.plusMinutes(servicio.getDuracionMinutos());

        if (!fin.isAfter(inicio)) {
            throw new ReglaNegocioException("El turno no puede pasar de la medianoche");
        }
        LocalDateTime ahora = LocalDateTime.now(clock);
        if (LocalDateTime.of(fecha, inicio).isBefore(ahora)) {
            throw new ReglaNegocioException("No se pueden reservar turnos en el pasado");
        }
        if (!barbero.isActivo()) {
            throw new ReglaNegocioException("El barbero " + barbero.getNombreCompleto() + " no está disponible");
        }
        if (!servicio.isActivo()) {
            throw new ReglaNegocioException("El servicio " + servicio.getNombre() + " no está disponible");
        }

        HorarioBarbero horario = horarioRepository.findByBarberoIdAndDiaSemana(barbero.getId(), fecha.getDayOfWeek())
                .orElseThrow(() -> new ReglaNegocioException("El barbero no atiende los días "
                        + fecha.getDayOfWeek().getDisplayName(TextStyle.FULL, ES)));
        if (inicio.isBefore(horario.getHoraInicio()) || fin.isAfter(horario.getHoraFin())) {
            throw new ReglaNegocioException("El turno debe estar dentro del horario del barbero ("
                    + horario.getHoraInicio() + " - " + horario.getHoraFin() + ")");
        }

        // Serializa las reservas concurrentes: sin estos bloqueos, dos peticiones simultáneas pasan
        // la comprobación de cruces a la vez y ambas guardan el turno. Siempre se bloquea primero el
        // barbero y luego el cliente (orden fijo, así no hay interbloqueos). Se liberan al terminar
        // la transacción, cuando el turno nuevo ya es visible para los demás.
        barberoRepository.findByIdParaActualizar(barbero.getId());
        clienteRepository.findByIdParaActualizar(turno.getCliente().getId());

        Long turnoId = turno.getId();
        boolean cruceBarbero = turnoRepository
                .findSolapadosBarbero(barbero.getId(), fecha, inicio, fin, EstadoTurno.ACTIVOS).stream()
                .anyMatch(t -> !t.getId().equals(turnoId));
        if (cruceBarbero) {
            throw ReglaNegocioException.conflicto("El barbero ya tiene un turno en ese horario");
        }
        boolean cruceCliente = turnoRepository
                .findSolapadosCliente(turno.getCliente().getId(), fecha, inicio, fin, EstadoTurno.ACTIVOS).stream()
                .anyMatch(t -> !t.getId().equals(turnoId));
        if (cruceCliente) {
            throw ReglaNegocioException.conflicto("El cliente ya tiene otro turno en ese horario");
        }

        turno.setHoraFin(fin);
    }

    private void verificarPropietario(Turno turno, UsuarioActual usuario) {
        if (usuario.esCliente() && !turno.getCliente().getId().equals(referenciaCliente(usuario))) {
            throw ReglaNegocioException.prohibido("No puede acceder a turnos de otros clientes");
        }
    }

    /**
     * Un barbero puede consultar toda la agenda, pero solo modificar (editar, cambiar de estado,
     * registrar ventas) los turnos que son suyos. El administrador y las llamadas internas no tienen límite.
     */
    private void verificarGestion(Turno turno, UsuarioActual usuario) {
        if (usuario.esBarbero() && !turno.getBarbero().getId().equals(usuario.referenciaId())) {
            throw ReglaNegocioException.prohibido("Solo puede modificar sus propios turnos");
        }
    }

    private Long referenciaCliente(UsuarioActual usuario) {
        if (usuario.referenciaId() == null) {
            throw ReglaNegocioException.prohibido("El usuario no está asociado a un cliente");
        }
        return usuario.referenciaId();
    }

    private Turno buscar(Long id) {
        return turnoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Turno", id));
    }

    private Cliente buscarCliente(Long id) {
        return clienteRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Cliente", id));
    }

    private Barbero buscarBarbero(Long id) {
        return barberoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Barbero", id));
    }

    private Servicio buscarServicio(Long id) {
        return servicioRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Servicio", id));
    }
}
