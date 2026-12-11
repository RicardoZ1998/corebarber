package com.corebarber.turnos.repository;

import com.corebarber.turnos.entity.EstadoTurno;
import com.corebarber.turnos.entity.Turno;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDate;

public final class TurnoSpecs {

    private TurnoSpecs() {
    }

    public static Specification<Turno> filtrar(LocalDate fecha, Long barberoId, Long clienteId, EstadoTurno estado) {
        Specification<Turno> spec = Specification.where(null);
        if (fecha != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("fecha"), fecha));
        }
        if (barberoId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("barbero").get("id"), barberoId));
        }
        if (clienteId != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("cliente").get("id"), clienteId));
        }
        if (estado != null) {
            spec = spec.and((root, q, cb) -> cb.equal(root.get("estado"), estado));
        }
        return spec;
    }
}
