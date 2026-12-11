package com.corebarber.turnos.controller;

import com.corebarber.turnos.dto.BarberoDto;
import com.corebarber.turnos.dto.HorarioDto;
import com.corebarber.turnos.service.BarberoService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/barberos")
@RequiredArgsConstructor
@Tag(name = "Barberos y horarios")
public class BarberoController {

    private final BarberoService barberoService;

    @GetMapping
    public List<BarberoDto.Response> listar(@RequestParam(defaultValue = "false") boolean activos) {
        return barberoService.listar(activos);
    }

    @GetMapping("/{id}")
    public BarberoDto.Response obtener(@PathVariable Long id) {
        return barberoService.obtener(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BarberoDto.Response crear(@Valid @RequestBody BarberoDto.Request request) {
        return barberoService.crear(request);
    }

    @PutMapping("/{id}")
    public BarberoDto.Response actualizar(@PathVariable Long id, @Valid @RequestBody BarberoDto.Request request) {
        return barberoService.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id) {
        barberoService.eliminar(id);
    }

    @GetMapping("/{id}/horarios")
    public List<HorarioDto.Response> listarHorarios(@PathVariable Long id) {
        return barberoService.listarHorarios(id);
    }

    @PostMapping("/{id}/horarios")
    @ResponseStatus(HttpStatus.CREATED)
    public HorarioDto.Response crearHorario(@PathVariable Long id, @Valid @RequestBody HorarioDto.Request request) {
        return barberoService.crearHorario(id, request);
    }

    @PutMapping("/{id}/horarios/{horarioId}")
    public HorarioDto.Response actualizarHorario(@PathVariable Long id, @PathVariable Long horarioId,
                                                 @Valid @RequestBody HorarioDto.Request request) {
        return barberoService.actualizarHorario(id, horarioId, request);
    }

    @DeleteMapping("/{id}/horarios/{horarioId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminarHorario(@PathVariable Long id, @PathVariable Long horarioId) {
        barberoService.eliminarHorario(id, horarioId);
    }
}
