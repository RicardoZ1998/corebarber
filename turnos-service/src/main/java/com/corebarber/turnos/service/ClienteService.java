package com.corebarber.turnos.service;

import com.corebarber.turnos.dto.ClienteDto;
import com.corebarber.turnos.entity.Cliente;
import com.corebarber.turnos.exception.RecursoNoEncontradoException;
import com.corebarber.turnos.exception.ReglaNegocioException;
import com.corebarber.turnos.mapper.TurnosMapper;
import com.corebarber.turnos.repository.ClienteRepository;
import com.corebarber.turnos.repository.TurnoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ClienteService {

    private final ClienteRepository clienteRepository;
    private final TurnoRepository turnoRepository;

    @Transactional(readOnly = true)
    public List<ClienteDto.Response> listar(String busqueda) {
        List<Cliente> clientes = (busqueda == null || busqueda.isBlank())
                ? clienteRepository.findAll(Sort.by("nombres", "apellidos"))
                : clienteRepository.buscar(busqueda.trim());
        return clientes.stream().map(TurnosMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ClienteDto.Response obtener(Long id) {
        return TurnosMapper.toResponse(buscar(id));
    }

    public ClienteDto.Response crear(ClienteDto.Request request) {
        if (clienteRepository.existsByEmailIgnoreCase(request.email().trim())) {
            throw ReglaNegocioException.conflicto("Ya existe un cliente con el email " + request.email());
        }
        Cliente cliente = new Cliente();
        TurnosMapper.actualizar(cliente, request);
        return TurnosMapper.toResponse(clienteRepository.save(cliente));
    }

    public ClienteDto.Response actualizar(Long id, ClienteDto.Request request) {
        Cliente cliente = buscar(id);
        if (clienteRepository.existsByEmailIgnoreCaseAndIdNot(request.email().trim(), id)) {
            throw ReglaNegocioException.conflicto("Ya existe otro cliente con el email " + request.email());
        }
        TurnosMapper.actualizar(cliente, request);
        return TurnosMapper.toResponse(cliente);
    }

    public void eliminar(Long id) {
        Cliente cliente = buscar(id);
        if (turnoRepository.existsByClienteId(id)) {
            throw ReglaNegocioException.conflicto("No se puede eliminar el cliente porque tiene turnos registrados");
        }
        clienteRepository.delete(cliente);
    }

    private Cliente buscar(Long id) {
        return clienteRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Cliente", id));
    }
}
