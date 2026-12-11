package com.corebarber.inventario.service;

import com.corebarber.inventario.dto.MovimientoDto;
import com.corebarber.inventario.dto.ProductoDto;
import com.corebarber.inventario.entity.MovimientoInventario;
import com.corebarber.inventario.entity.Producto;
import com.corebarber.inventario.entity.TipoMovimiento;
import com.corebarber.inventario.exception.RecursoNoEncontradoException;
import com.corebarber.inventario.exception.ReglaNegocioException;
import com.corebarber.inventario.mapper.InventarioMapper;
import com.corebarber.inventario.repository.MovimientoRepository;
import com.corebarber.inventario.repository.ProductoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class ProductoService {

    private final ProductoRepository productoRepository;
    private final MovimientoRepository movimientoRepository;

    @Transactional(readOnly = true)
    public List<ProductoDto.Response> listar(String busqueda, boolean soloBajoStock) {
        List<Producto> productos;
        if (soloBajoStock) {
            productos = productoRepository.findBajoStock();
        } else if (busqueda != null && !busqueda.isBlank()) {
            productos = productoRepository.buscar(busqueda.trim());
        } else {
            productos = productoRepository.findAll(Sort.by("nombre"));
        }
        return productos.stream().map(InventarioMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductoDto.Response obtener(Long id) {
        return InventarioMapper.toResponse(buscar(id));
    }

    public ProductoDto.Response crear(ProductoDto.Request request) {
        if (productoRepository.existsByNombreIgnoreCase(request.nombre().trim())) {
            throw ReglaNegocioException.conflicto("Ya existe un producto llamado " + request.nombre());
        }
        Producto producto = new Producto();
        InventarioMapper.actualizar(producto, request);
        producto.setStock(0);
        producto = productoRepository.save(producto);

        int stockInicial = request.stock() == null ? 0 : request.stock();
        if (stockInicial > 0) {
            aplicarMovimiento(producto, new MovimientoDto.Request(TipoMovimiento.ENTRADA, stockInicial,
                    "Stock inicial", null));
        }
        return InventarioMapper.toResponse(producto);
    }

    public ProductoDto.Response actualizar(Long id, ProductoDto.Request request) {
        Producto producto = buscar(id);
        if (productoRepository.existsByNombreIgnoreCaseAndIdNot(request.nombre().trim(), id)) {
            throw ReglaNegocioException.conflicto("Ya existe otro producto llamado " + request.nombre());
        }
        InventarioMapper.actualizar(producto, request);
        return InventarioMapper.toResponse(producto);
    }

    public void eliminar(Long id) {
        Producto producto = buscar(id);
        if (movimientoRepository.existsByProductoIdAndTurnoIdIsNotNull(id)) {
            throw ReglaNegocioException.conflicto(
                    "No se puede eliminar el producto porque tiene ventas registradas. Puede desactivarlo.");
        }
        productoRepository.delete(producto);
    }

    // ----- Movimientos -----

    @Transactional(readOnly = true)
    public List<MovimientoDto.Response> movimientosDeProducto(Long productoId) {
        buscar(productoId);
        return movimientoRepository.findByProductoIdOrderByFechaDesc(productoId).stream()
                .map(InventarioMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MovimientoDto.Response> movimientos(Long turnoId) {
        List<MovimientoInventario> lista = turnoId != null
                ? movimientoRepository.findByTurnoIdOrderByFechaDesc(turnoId)
                : movimientoRepository.findTop100ByOrderByFechaDesc();
        return lista.stream().map(InventarioMapper::toResponse).toList();
    }

    public MovimientoDto.Response registrarMovimiento(Long productoId, MovimientoDto.Request request) {
        Producto producto = productoRepository.findByIdParaActualizar(productoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Producto", productoId));
        if (request.tipo() == TipoMovimiento.SALIDA && !producto.isActivo()) {
            throw new ReglaNegocioException("El producto " + producto.getNombre() + " está inactivo");
        }
        return InventarioMapper.toResponse(aplicarMovimiento(producto, request));
    }

    private MovimientoInventario aplicarMovimiento(Producto producto, MovimientoDto.Request request) {
        int cantidad = request.cantidad();
        if (request.tipo() == TipoMovimiento.SALIDA) {
            if (producto.getStock() < cantidad) {
                throw new ReglaNegocioException("Stock insuficiente de " + producto.getNombre()
                        + ". Disponible: " + producto.getStock());
            }
            producto.setStock(producto.getStock() - cantidad);
        } else {
            producto.setStock(producto.getStock() + cantidad);
        }

        MovimientoInventario movimiento = new MovimientoInventario();
        movimiento.setProducto(producto);
        movimiento.setTipo(request.tipo());
        movimiento.setCantidad(cantidad);
        movimiento.setPrecioUnitario(producto.getPrecio());
        movimiento.setMotivo(request.motivo());
        movimiento.setTurnoId(request.turnoId());
        return movimientoRepository.save(movimiento);
    }

    private Producto buscar(Long id) {
        return productoRepository.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Producto", id));
    }
}
