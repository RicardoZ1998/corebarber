package com.corebarber.turnos.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "inventario-service", fallbackFactory = InventarioClientFallbackFactory.class)
public interface InventarioClient {

    @PostMapping("/api/productos/{productoId}/movimientos")
    MovimientoDto.Response registrarMovimiento(@PathVariable("productoId") Long productoId,
                                               @RequestBody MovimientoDto.Request request);

    @GetMapping("/api/movimientos")
    List<MovimientoDto.Response> movimientosPorTurno(@RequestParam("turnoId") Long turnoId);
}
