package com.corebarber.turnos.repository;

import com.corebarber.turnos.entity.EstadoTurno;
import com.corebarber.turnos.entity.Turno;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface TurnoRepository extends JpaRepository<Turno, Long>, JpaSpecificationExecutor<Turno> {

    @Override
    @EntityGraph(attributePaths = {"cliente", "barbero", "servicio"})
    List<Turno> findAll(Specification<Turno> spec, Sort sort);

    @Override
    @EntityGraph(attributePaths = {"cliente", "barbero", "servicio"})
    Optional<Turno> findById(Long id);

    @Query("""
            select t from Turno t
            where t.barbero.id = :barberoId
              and t.fecha = :fecha
              and t.estado in :estados
              and t.horaInicio < :fin
              and t.horaFin > :inicio
            """)
    List<Turno> findSolapadosBarbero(@Param("barberoId") Long barberoId,
                                     @Param("fecha") LocalDate fecha,
                                     @Param("inicio") LocalTime inicio,
                                     @Param("fin") LocalTime fin,
                                     @Param("estados") Collection<EstadoTurno> estados);

    @Query("""
            select t from Turno t
            where t.cliente.id = :clienteId
              and t.fecha = :fecha
              and t.estado in :estados
              and t.horaInicio < :fin
              and t.horaFin > :inicio
            """)
    List<Turno> findSolapadosCliente(@Param("clienteId") Long clienteId,
                                     @Param("fecha") LocalDate fecha,
                                     @Param("inicio") LocalTime inicio,
                                     @Param("fin") LocalTime fin,
                                     @Param("estados") Collection<EstadoTurno> estados);

    List<Turno> findByBarberoIdAndFechaAndEstadoIn(Long barberoId, LocalDate fecha, Collection<EstadoTurno> estados);

    boolean existsByClienteId(Long clienteId);

    boolean existsByBarberoId(Long barberoId);

    boolean existsByServicioId(Long servicioId);
}
