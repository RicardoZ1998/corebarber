package com.corebarber.turnos.client;

import com.corebarber.turnos.exception.ReglaNegocioException;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.RequestTemplate;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.concurrent.TimeoutException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Fallback del Circuit Breaker de inventario")
class InventarioClientFallbackFactoryTest {

    private final InventarioClientFallbackFactory fabrica = new InventarioClientFallbackFactory(new ObjectMapper());
    private final MovimientoDto.Request venta = new MovimientoDto.Request("SALIDA", 1, "Venta", 1L);

    private FeignException respuesta(int status, String cuerpo) {
        Request peticion = Request.create(Request.HttpMethod.POST, "http://inventario-service/api/productos/4/movimientos",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, new RequestTemplate());
        return FeignException.errorStatus("registrarMovimiento",
                feign.Response.builder().status(status).reason("x").request(peticion)
                        .headers(Collections.emptyMap()).body(cuerpo, StandardCharsets.UTF_8).build());
    }

    private void esperar(Throwable causa, HttpStatus estado, String texto) {
        assertThatThrownBy(() -> fabrica.create(causa).registrarMovimiento(4L, venta))
                .isInstanceOfSatisfying(ReglaNegocioException.class, e -> {
                    assertThat(e.getStatus()).isEqualTo(estado);
                    assertThat(e.getMessage()).contains(texto);
                });
    }

    @Test
    @DisplayName("un error de negocio 4xx del inventario se propaga con su mensaje y su código")
    void propagaErroresDeNegocio() {
        esperar(respuesta(400, "{\"message\":\"Stock insuficiente de Aceite. Disponible: 1\"}"),
                HttpStatus.BAD_REQUEST, "Stock insuficiente");
        esperar(respuesta(404, "{\"message\":\"Producto con id 9 no existe\"}"), HttpStatus.NOT_FOUND, "no existe");
    }

    @Test
    @DisplayName("un 4xx con cuerpo ilegible usa un mensaje genérico")
    void cuerpoIlegible() {
        esperar(respuesta(400, "<html>error</html>"), HttpStatus.BAD_REQUEST, "Error en el servicio de inventario");
    }

    @Test
    @DisplayName("un 5xx se informa como servicio no disponible (503)")
    void erroresDelServidor() {
        esperar(respuesta(500, "{\"message\":\"boom\"}"), HttpStatus.SERVICE_UNAVAILABLE, "no está disponible");
    }

    @Test
    @DisplayName("un tiempo agotado se informa como servicio no disponible (503)")
    void tiempoAgotado() {
        esperar(new TimeoutException("5s"), HttpStatus.SERVICE_UNAVAILABLE, "no está disponible");
    }

    @Test
    @DisplayName("con el circuito abierto se responde 503 sin llamar al servicio")
    void circuitoAbierto() {
        CircuitBreaker abierto = CircuitBreaker.ofDefaults("inventario");
        abierto.transitionToOpenState();

        esperar(CallNotPermittedException.createCallNotPermittedException(abierto),
                HttpStatus.SERVICE_UNAVAILABLE, "no está disponible");
    }

    @Test
    @DisplayName("consultar las ventas con inventario caído también da 503, no una lista vacía")
    void consultaNoDevuelveListaVacia() {
        assertThatThrownBy(() -> fabrica.create(new TimeoutException("5s")).movimientosPorTurno(1L))
                .isInstanceOfSatisfying(ReglaNegocioException.class,
                        e -> assertThat(e.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }
}
