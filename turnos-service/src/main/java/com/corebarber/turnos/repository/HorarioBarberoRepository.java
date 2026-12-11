package com.corebarber.turnos.repository;

import com.corebarber.turnos.entity.HorarioBarbero;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.List;
import java.util.Optional;

public interface HorarioBarberoRepository extends JpaRepository<HorarioBarbero, Long> {

    List<HorarioBarbero> findByBarberoId(Long barberoId);

    Optional<HorarioBarbero> findByBarberoIdAndDiaSemana(Long barberoId, DayOfWeek diaSemana);

    Optional<HorarioBarbero> findByIdAndBarberoId(Long id, Long barberoId);
}
