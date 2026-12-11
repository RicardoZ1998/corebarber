package com.corebarber.inventario.repository;

import com.corebarber.inventario.entity.Producto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductoRepository extends JpaRepository<Producto, Long> {

    boolean existsByNombreIgnoreCase(String nombre);

    boolean existsByNombreIgnoreCaseAndIdNot(String nombre, Long id);

    @Query("select p from Producto p where p.stock <= p.stockMinimo order by p.stock asc")
    List<Producto> findBajoStock();

    @Query("""
            select p from Producto p
            where lower(p.nombre) like lower(concat('%', :q, '%'))
               or lower(p.marca) like lower(concat('%', :q, '%'))
            order by p.nombre
            """)
    List<Producto> buscar(@Param("q") String q);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Producto p where p.id = :id")
    Optional<Producto> findByIdParaActualizar(@Param("id") Long id);
}
