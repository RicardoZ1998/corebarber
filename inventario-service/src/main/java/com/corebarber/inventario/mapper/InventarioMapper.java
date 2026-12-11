package com.corebarber.inventario.mapper;

import com.corebarber.inventario.dto.MovimientoDto;
import com.corebarber.inventario.dto.ProductoDto;
import com.corebarber.inventario.entity.MovimientoInventario;
import com.corebarber.inventario.entity.Producto;

import java.math.BigDecimal;

public final class InventarioMapper {

    private InventarioMapper() {
    }

    public static ProductoDto.Response toResponse(Producto p) {
        return new ProductoDto.Response(p.getId(), p.getNombre(), p.getMarca(), p.getCategoria(), p.getDescripcion(),
                p.getPrecio(), p.getStock(), p.getStockMinimo(), p.isActivo(), p.isBajoStock());
    }

    public static void actualizar(Producto p, ProductoDto.Request r) {
        p.setNombre(r.nombre().trim());
        p.setMarca(r.marca());
        p.setCategoria(r.categoria());
        p.setDescripcion(r.descripcion());
        p.setPrecio(r.precio());
        p.setStockMinimo(r.stockMinimo());
        if (r.activo() != null) {
            p.setActivo(r.activo());
        }
    }

    public static MovimientoDto.Response toResponse(MovimientoInventario m) {
        BigDecimal total = m.getPrecioUnitario().multiply(BigDecimal.valueOf(m.getCantidad()));
        return new MovimientoDto.Response(m.getId(), m.getProducto().getId(), m.getProducto().getNombre(),
                m.getTipo(), m.getCantidad(), m.getPrecioUnitario(), total, m.getFecha(), m.getMotivo(),
                m.getTurnoId());
    }
}
