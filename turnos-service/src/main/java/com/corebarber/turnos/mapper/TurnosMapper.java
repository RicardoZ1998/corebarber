package com.corebarber.turnos.mapper;

import com.corebarber.turnos.dto.BarberoDto;
import com.corebarber.turnos.dto.ClienteDto;
import com.corebarber.turnos.dto.HorarioDto;
import com.corebarber.turnos.dto.ServicioDto;
import com.corebarber.turnos.dto.TurnoDto;
import com.corebarber.turnos.entity.Barbero;
import com.corebarber.turnos.entity.Cliente;
import com.corebarber.turnos.entity.HorarioBarbero;
import com.corebarber.turnos.entity.Servicio;
import com.corebarber.turnos.entity.Turno;

import java.util.Comparator;

public final class TurnosMapper {

    private TurnosMapper() {
    }

    public static ClienteDto.Response toResponse(Cliente c) {
        return new ClienteDto.Response(c.getId(), c.getNombres(), c.getApellidos(), c.getNombreCompleto(),
                c.getTelefono(), c.getEmail(), c.getFechaNacimiento(), c.getFechaRegistro());
    }

    public static void actualizar(Cliente c, ClienteDto.Request r) {
        c.setNombres(r.nombres().trim());
        c.setApellidos(r.apellidos().trim());
        c.setTelefono(r.telefono().trim());
        c.setEmail(r.email().trim().toLowerCase());
        c.setFechaNacimiento(r.fechaNacimiento());
    }

    public static BarberoDto.Response toResponse(Barbero b) {
        return new BarberoDto.Response(b.getId(), b.getNombres(), b.getApellidos(), b.getNombreCompleto(),
                b.getTelefono(), b.getEmail(), b.getEspecialidad(), b.getAniosExperiencia(), b.isActivo(),
                b.getHorarios().stream()
                        .sorted(Comparator.comparing(HorarioBarbero::getDiaSemana))
                        .map(TurnosMapper::toResponse)
                        .toList());
    }

    public static void actualizar(Barbero b, BarberoDto.Request r) {
        b.setNombres(r.nombres().trim());
        b.setApellidos(r.apellidos().trim());
        b.setTelefono(r.telefono().trim());
        b.setEmail(r.email().trim().toLowerCase());
        b.setEspecialidad(r.especialidad());
        b.setAniosExperiencia(r.aniosExperiencia());
        if (r.activo() != null) {
            b.setActivo(r.activo());
        }
    }

    public static HorarioDto.Response toResponse(HorarioBarbero h) {
        return new HorarioDto.Response(h.getId(), h.getDiaSemana(), h.getHoraInicio(), h.getHoraFin());
    }

    public static ServicioDto.Response toResponse(Servicio s) {
        return new ServicioDto.Response(s.getId(), s.getNombre(), s.getDescripcion(), s.getPrecio(),
                s.getDuracionMinutos(), s.isActivo());
    }

    public static void actualizar(Servicio s, ServicioDto.Request r) {
        s.setNombre(r.nombre().trim());
        s.setDescripcion(r.descripcion());
        s.setPrecio(r.precio());
        s.setDuracionMinutos(r.duracionMinutos());
        if (r.activo() != null) {
            s.setActivo(r.activo());
        }
    }

    public static TurnoDto.Response toResponse(Turno t) {
        return new TurnoDto.Response(t.getId(), t.getFecha(), t.getHoraInicio(), t.getHoraFin(), t.getEstado(),
                t.getPrecio(), t.getObservaciones(), t.getFechaCreacion(),
                t.getCliente().getId(), t.getCliente().getNombreCompleto(), t.getCliente().getTelefono(),
                t.getBarbero().getId(), t.getBarbero().getNombreCompleto(),
                t.getServicio().getId(), t.getServicio().getNombre(), t.getServicio().getDuracionMinutos());
    }
}
