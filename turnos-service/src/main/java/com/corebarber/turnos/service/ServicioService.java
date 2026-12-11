package com.corebarber.turnos.service;

import com.corebarber.turnos.dto.ServicioDto;
import com.corebarber.turnos.entity.Servicio;
import com.corebarber.turnos.exception.RecursoNoEncontradoException;
import com.corebarber.turnos.exception.ReglaNegocioException;
import com.corebarber.turnos.mapper.TurnosMapper;
import com.corebarber.turnos.repository.ServicioRepository;
import com.corebarber.turnos.repository.TurnoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ServicioService {

    private final ServicioRepository servicioRepository;
    private final TurnoRepository turnoRepository;

    @Transactional(readOnly = true)
    public List<ServicioDto.Response> listar(boolean soloActivos) {
        List<Servicio> servicios = soloActivos
                ? servicioRepository.findByActivoTrueOrderByNombreAsc()
                : servicioRepository.findAll(Sort.by("nombre"));
        return servicios.stream().map(TurnosMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ServicioDto.Response obtener(Long id) {
        return TurnosMapper.toResponse(buscar(id));
    }

    public ServicioDto.Response crear(ServicioDto.Request request) {
        if (servicioRepository.existsByNombreIgnoreCase(request.nombre().trim())) {
            throw ReglaNegocioException.conflicto("Ya existe un servicio llamado " + request.nombre());
        }
        Servicio servicio = new Servicio();
        TurnosMapper.actualizar(servicio, request);
        return TurnosMapper.toResponse(servicioRepository.save(servicio));
    }

    public ServicioDto.Response actualizar(Long id, ServicioDto.Request request) {
        Servicio servicio = buscar(id);
        if (servicioRepository.existsByNombreIgnoreCaseAndIdNot(request.nombre().trim(), id)) {
            throw ReglaNegocioException.conflicto("Ya existe otro servicio llamado " + request.nombre());
        }
        TurnosMapper.actualizar(servicio, request);
        return TurnosMapper.toResponse(servicio);
    }

    public void eliminar(Long id) {
        Servicio servicio = buscar(id);
        if (turnoRepository.existsByServicioId(id)) {
            throw ReglaNegocioException.conflicto(
                    "No se puede eliminar el servicio porque tiene turnos asociados. Puede desactivarlo.");
        }
        servicioRepository.delete(servicio);
    }

    private Servicio buscar(Long id) {
        return servicioRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Servicio", id));
    }
}
