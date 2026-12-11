package com.corebarber.turnos.controller;

import com.corebarber.turnos.dto.ServicioDto;
import com.corebarber.turnos.service.ServicioService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/servicios")
@RequiredArgsConstructor
@Tag(name = "Servicios")
public class ServicioController {

    private final ServicioService servicioService;

    @GetMapping
    public List<ServicioDto.Response> listar(@RequestParam(defaultValue = "false") boolean activos) {
        return servicioService.listar(activos);
    }

    @GetMapping("/{id}")
    public ServicioDto.Response obtener(@PathVariable Long id) {
        return servicioService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ServicioDto.Response crear(@Valid @RequestBody ServicioDto.Request request) {
        return servicioService.crear(request);
    }

    @PutMapping("/{id}")
    public ServicioDto.Response actualizar(@PathVariable Long id, @Valid @RequestBody ServicioDto.Request request) {
        return servicioService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        servicioService.eliminar(id);
    }
}
