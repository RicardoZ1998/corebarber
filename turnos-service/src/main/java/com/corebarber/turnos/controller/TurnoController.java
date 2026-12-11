package com.corebarber.turnos.controller;

import com.corebarber.turnos.client.MovimientoDto;
import com.corebarber.turnos.dto.TurnoDto;
import com.corebarber.turnos.dto.UsuarioActual;
import com.corebarber.turnos.entity.EstadoTurno;
import com.corebarber.turnos.service.TurnoService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/turnos")
@RequiredArgsConstructor
@Tag(name = "Turnos")
public class TurnoController {

    private final TurnoService turnoService;

    @GetMapping
    public List<TurnoDto.Response> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam(required = false) Long barberoId,
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) EstadoTurno estado,
            @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.listar(fecha, barberoId, clienteId, estado, usuario);
    }

    @GetMapping("/disponibilidad")
    public TurnoDto.Disponibilidad disponibilidad(
            @RequestParam Long barberoId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fecha,
            @RequestParam Long servicioId) {
        return turnoService.disponibilidad(barberoId, fecha, servicioId);
    }

    @GetMapping("/{id}")
    public TurnoDto.Response obtener(@PathVariable Long id, @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.obtener(id, usuario);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TurnoDto.Response crear(@Valid @RequestBody TurnoDto.Request request,
                                   @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.crear(request, usuario);
    }

    @PutMapping("/{id}")
    public TurnoDto.Response actualizar(@PathVariable Long id, @Valid @RequestBody TurnoDto.Request request,
                                        @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.actualizar(id, request, usuario);
    }

    @PatchMapping("/{id}/estado")
    public TurnoDto.Response cambiarEstado(@PathVariable Long id, @Valid @RequestBody TurnoDto.CambioEstado request,
                                           @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.cambiarEstado(id, request.estado(), usuario);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(@PathVariable Long id, @Parameter(hidden = true) UsuarioActual usuario) {
        turnoService.eliminar(id, usuario);
    }

    @GetMapping("/{id}/productos")
    public List<MovimientoDto.Response> productosVendidos(@PathVariable Long id,
                                                          @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.productosVendidos(id, usuario);
    }

    @PostMapping("/{id}/productos")
    @ResponseStatus(HttpStatus.CREATED)
    public MovimientoDto.Response venderProducto(@PathVariable Long id,
                                                 @Valid @RequestBody TurnoDto.VentaProducto request,
                                                 @Parameter(hidden = true) UsuarioActual usuario) {
        return turnoService.venderProducto(id, request, usuario);
    }
}
