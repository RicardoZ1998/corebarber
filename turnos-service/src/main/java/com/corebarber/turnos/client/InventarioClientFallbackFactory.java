package com.corebarber.turnos.client;

import com.corebarber.turnos.exception.ReglaNegocioException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Fallback del Circuit Breaker: los errores de negocio (4xx) del inventario se propagan
 * con su mensaje; las caídas o el circuito abierto se informan como servicio no disponible (503),
 * tanto al vender como al consultar las ventas de un turno.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class InventarioClientFallbackFactory implements FallbackFactory<InventarioClient> {

    private final ObjectMapper objectMapper;

    @Override
    public InventarioClient create(Throwable cause) {
        return new InventarioClient() {
            @Override
            public MovimientoDto.Response registrarMovimiento(Long productoId, MovimientoDto.Request request) {
                throw traducir(cause);
            }

            @Override
            public List<MovimientoDto.Response> movimientosPorTurno(Long turnoId) {
                // No se devuelve una lista vacía: "sin ventas" y "no se pudo consultar" son cosas distintas.
                throw traducir(cause);
            }
        };
    }

    private RuntimeException traducir(Throwable cause) {
        if (cause instanceof FeignException fe && fe.status() >= 400 && fe.status() < 500) {
            return new ReglaNegocioException(HttpStatus.valueOf(fe.status()), extraerMensaje(fe));
        }
        log.error("Fallo al comunicarse con inventario-service", cause);
        return ReglaNegocioException.noDisponible(
                "El servicio de inventario no está disponible en este momento. Intente más tarde.");
    }

    private String extraerMensaje(FeignException fe) {
        try {
            JsonNode body = objectMapper.readTree(fe.contentUTF8());
            if (body.hasNonNull("message")) {
                return body.get("message").asText();
            }
        } catch (Exception ignored) {
            // cuerpo no JSON
        }
        return "Error en el servicio de inventario";
    }
}
