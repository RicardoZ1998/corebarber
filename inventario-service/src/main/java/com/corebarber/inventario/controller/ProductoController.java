package com.corebarber.inventario.controller;

import com.corebarber.inventario.dto.MovimientoDto;
import com.corebarber.inventario.dto.ProductoDto;
import com.corebarber.inventario.service.ProductoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
@Tag(name = "Productos")
public class ProductoController {

    private final ProductoService productoService;

    @GetMapping
    public List<ProductoDto.Response> listar(@RequestParam(required = false) String q,
                                             @RequestParam(defaultValue = "false") boolean bajoStock) {
        return productoService.listar(q, bajoStock);
    }

    @GetMapping("/{id}")
    public ProductoDto.Response obtener(@PathVariable Long id) {
        return productoService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductoDto.Response crear(@Valid @RequestBody ProductoDto.Request request) {
        return productoService.crear(request);
    }

    @PutMapping("/{id}")
    public ProductoDto.Response actualizar(@PathVariable Long id, @Valid @RequestBody ProductoDto.Request request) {
        return productoService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        productoService.eliminar(id);
    }

    @GetMapping("/{id}/movimientos")
    public List<MovimientoDto.Response> movimientos(@PathVariable Long id) {
        return productoService.movimientosDeProducto(id);
    }

    @PostMapping("/{id}/movimientos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoDto.Response registrarMovimiento(@PathVariable Long id,
                                                      @Valid @RequestBody MovimientoDto.Request request) {
        return productoService.registrarMovimiento(id, request);
    }
}
