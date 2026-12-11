package com.corebarber.turnos.repository;

import com.corebarber.turnos.entity.Barbero;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BarberoRepository extends JpaRepository<Barbero, Long> {

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    List<Barbero> findByActivoTrueOrderByNombresAsc();
}
