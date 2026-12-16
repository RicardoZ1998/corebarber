package com.corebarber.turnos.repository;

import com.corebarber.turnos.entity.Barbero;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BarberoRepository extends JpaRepository<Barbero, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    List<Barbero> findByActivoTrueOrderByNombresAsc();

    /** Bloquea la fila del barbero hasta el fin de la transacción: serializa las reservas de su agenda. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Barbero b where b.id = :id")
    Optional<Barbero> findByIdParaActualizar(@Param("id") Long id);
}
