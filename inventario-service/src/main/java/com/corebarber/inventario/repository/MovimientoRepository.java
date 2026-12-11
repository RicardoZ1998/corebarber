package com.corebarber.inventario.repository;

import com.corebarber.inventario.entity.MovimientoInventario;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MovimientoRepository extends JpaRepository<MovimientoInventario, Long> {

    @EntityGraph(attributePaths = "producto")
    List<MovimientoInventario> findByProductoIdOrderByFechaDesc(Long productoId);

    @EntityGraph(attributePaths = "producto")
    List<MovimientoInventario> findByTurnoIdOrderByFechaDesc(Long turnoId);

    @EntityGraph(attributePaths = "producto")
    List<MovimientoInventario> findTop100ByOrderByFechaDesc();

    boolean existsByProductoIdAndTurnoIdIsNotNull(Long productoId);
}
