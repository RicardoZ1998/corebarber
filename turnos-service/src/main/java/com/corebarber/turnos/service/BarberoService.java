package com.corebarber.turnos.service;

import com.corebarber.turnos.dto.BarberoDto;
import com.corebarber.turnos.dto.HorarioDto;
import com.corebarber.turnos.entity.Barbero;
import com.corebarber.turnos.entity.HorarioBarbero;
import com.corebarber.turnos.exception.RecursoNoEncontradoException;
import com.corebarber.turnos.exception.ReglaNegocioException;
import com.corebarber.turnos.mapper.TurnosMapper;
import com.corebarber.turnos.repository.BarberoRepository;
import com.corebarber.turnos.repository.HorarioBarberoRepository;
import com.corebarber.turnos.repository.TurnoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class BarberoService {

    private final BarberoRepository barberoRepository;
    private final HorarioBarberoRepository horarioRepository;
    private final TurnoRepository turnoRepository;

    @Transactional(readOnly = true)
    public List<BarberoDto.Response> listar(boolean soloActivos) {
        List<Barbero> barberos = soloActivos
                ? barberoRepository.findByActivoTrueOrderByNombresAsc()
                : barberoRepository.findAll(Sort.by("nombres", "apellidos"));
        return barberos.stream().map(TurnosMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public BarberoDto.Response obtener(Long id) {
        return TurnosMapper.toResponse(buscar(id));
    }

    public BarberoDto.Response crear(BarberoDto.Request request) {
        if (barberoRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw ReglaNegocioException.conflicto("Ya existe un barbero con el email " + request.email());
        }
        Barbero barbero = new Barbero();
        TurnosMapper.actualizar(barbero, request);
        return TurnosMapper.toResponse(barberoRepository.save(barbero));
    }

    public BarberoDto.Response actualizar(Long id, BarberoDto.Request request) {
        Barbero barbero = buscar(id);
        if (barberoRepository.existsByEmailIgnoreCaseAndIdNot(request.email().trim(), id)) {
            throw ReglaNegocioException.conflicto("Ya existe otro barbero con el email " + request.email());
        }
        TurnosMapper.actualizar(barbero, request);
        return TurnosMapper.toResponse(barbero);
    }

    public void eliminar(Long id) {
        Barbero barbero = buscar(id);
        if (turnoRepository.existsByBarberoId(id)) {
            throw ReglaNegocioException.conflicto(
                    "No se puede eliminar el barbero porque tiene turnos registrados. Puede desactivarlo.");
        }
        barberoRepository.delete(barbero);
    }

    // ----- Horarios (entidad dependiente del barbero) -----

    @Transactional(readOnly = true)
    public List<HorarioDto.Response> listarHorarios(Long barberoId) {
        buscar(barberoId);
        return horarioRepository.findByBarberoId(barberoId).stream()
                .sorted(Comparator.comparing(HorarioBarbero::getDiaSemana))
                .map(TurnosMapper::toResponse)
                .toList();
    }

    public HorarioDto.Response crearHorario(Long barberoId, HorarioDto.Request request) {
        Barbero barbero = buscar(barberoId);
        validarRango(request);
        if (horarioRepository.findByBarberoIdAndDiaSemana(barberoId, request.diaSemana()).isPresent()) {
            throw ReglaNegocioException.conflicto("El barbero ya tiene un horario para ese día");
        }
        HorarioBarbero horario = new HorarioBarbero();
        horario.setBarbero(barbero);
        horario.setDiaSemana(request.diaSemana());
        horario.setHoraInicio(request.horaInicio());
        horario.setHoraFin(request.horaFin());
        barbero.getHorarios().add(horario);
        return TurnosMapper.toResponse(horarioRepository.save(horario));
    }

    public HorarioDto.Response actualizarHorario(Long barberoId, Long horarioId, HorarioDto.Request request) {
        HorarioBarbero horario = buscarHorario(barberoId, horarioId);
        validarRango(request);
        horarioRepository.findByBarberoIdAndDiaSemana(barberoId, request.diaSemana())
                .filter(otro -> !otro.getId().equals(horarioId))
                .ifPresent(otro -> {
                    throw ReglaNegocioException.conflicto("El barbero ya tiene un horario para ese día");
                });
        horario.setDiaSemana(request.diaSemana());
        horario.setHoraInicio(request.horaInicio());
        horario.setHoraFin(request.horaFin());
        return TurnosMapper.toResponse(horario);
    }

    public void eliminarHorario(Long barberoId, Long horarioId) {
        HorarioBarbero horario = buscarHorario(barberoId, horarioId);
        horario.getBarbero().getHorarios().remove(horario);
        horarioRepository.delete(horario);
    }

    private void validarRango(HorarioDto.Request request) {
        if (!request.horaFin().isAfter(request.horaInicio())) {
            throw new ReglaNegocioException("La hora de fin debe ser posterior a la hora de inicio");
        }
    }

    private Barbero buscar(Long id) {
        return barberoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Barbero", id));
    }

    private HorarioBarbero buscarHorario(Long barberoId, Long horarioId) {
        return horarioRepository.findByIdAndBarberoId(horarioId, barberoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Horario", horarioId));
    }
}
