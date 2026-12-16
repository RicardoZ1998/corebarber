package com.corebarber.turnos.repository;

import com.corebarber.turnos.entity.Cliente;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ClienteRepository extends JpaRepository<Cliente, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    @Query("""
            select c from Cliente c
            where lower(c.nombres) like lower(concat('%', :q, '%'))
               or lower(c.apellidos) like lower(concat('%', :q, '%'))
               or lower(c.email) like lower(concat('%', :q, '%'))
               or c.telefono like concat('%', :q, '%')
            order by c.nombres, c.apellidos
            """)
    List<Cliente> buscar(@Param("q") String q);

    /** Bloquea la fila del cliente hasta el fin de la transacción: evita turnos simultáneos solapados. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cliente c where c.id = :id")
    Optional<Cliente> findByIdParaActualizar(@Param("id") Long id);
}
