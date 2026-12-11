package com.corebarber.inventario.dto;

import com.corebarber.inventario.entity.CategoriaProducto;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public final class ProductoDto {

    private ProductoDto() {
    }

    /** El stock solo se usa al crear; después se modifica mediante movimientos. */
    public record Request(
            @NotBlank(message = "El nombre es obligatorio") @Size(max = 100) String nombre,
            @Size(max = 60) String marca,
            @NotNull(message = "La categoría es obligatoria") CategoriaProducto categoria,
            @Size(max = 255) String descripcion,
            @NotNull(message = "El precio es obligatorio")
            @DecimalMin(value = "0.0", inclusive = false, message = "El precio debe ser mayor a 0") BigDecimal precio,
            @Min(value = 0, message = "El stock no puede ser negativo") Integer stock,
            @NotNull(message = "El stock mínimo es obligatorio")
            @Min(value = 0, message = "El stock mínimo no puede ser negativo") Integer stockMinimo,
            Boolean activo) {
    }

    public record Response(Long id, String nombre, String marca, CategoriaProducto categoria, String descripcion,
                           BigDecimal precio, Integer stock, Integer stockMinimo, boolean activo, boolean bajoStock) {
    }
}
