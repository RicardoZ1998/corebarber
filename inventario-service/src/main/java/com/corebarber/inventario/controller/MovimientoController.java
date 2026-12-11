package com.corebarber.inventario.controller;

import com.corebarber.inventario.dto.MovimientoDto;
import com.corebarber.inventario.service.ProductoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/movimientos")
@RequiredArgsConstructor
@Tag(name = "Movimientos de inventario")
public class MovimientoController {

    private final ProductoService productoService;

    @GetMapping
    public List<MovimientoDto.Response> listar(@RequestParam(required = false) Long turnoId) {
        return productoService.movimientos(turnoId);
    }
}
