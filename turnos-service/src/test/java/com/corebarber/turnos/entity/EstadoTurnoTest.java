package com.corebarber.turnos.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static com.corebarber.turnos.entity.EstadoTurno.*;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Flujo de estados de un turno")
class EstadoTurnoTest {

    @ParameterizedTest(name = "{0} -> {1} está permitido")
    @CsvSource({
            "PENDIENTE, CONFIRMADO",
            "PENDIENTE, CANCELADO",
            "CONFIRMADO, COMPLETADO",
            "CONFIRMADO, CANCELADO",
            "CONFIRMADO, NO_ASISTIO"
    })
    void transicionesPermitidas(EstadoTurno desde, EstadoTurno hacia) {
        assertThat(desde.puedeCambiarA(hacia)).isTrue();
    }

    @ParameterizedTest(name = "{0} -> {1} está prohibido")
    @CsvSource({
            "PENDIENTE, COMPLETADO",
            "PENDIENTE, NO_ASISTIO",
            "PENDIENTE, PENDIENTE",
            "CONFIRMADO, PENDIENTE",
            "CONFIRMADO, CONFIRMADO",
            "COMPLETADO, CANCELADO",
            "COMPLETADO, CONFIRMADO",
            "CANCELADO, CONFIRMADO",
            "CANCELADO, PENDIENTE",
            "NO_ASISTIO, COMPLETADO"
    })
    void transicionesProhibidas(EstadoTurno desde, EstadoTurno hacia) {
        assertThat(desde.puedeCambiarA(hacia)).isFalse();
    }

    @Test
    @DisplayName("Los estados finales no admiten ningún cambio")
    void estadosFinalesNoCambian() {
        for (EstadoTurno final_ : new EstadoTurno[]{COMPLETADO, CANCELADO, NO_ASISTIO}) {
            for (EstadoTurno otro : EstadoTurno.values()) {
                assertThat(final_.puedeCambiarA(otro)).as("%s -> %s", final_, otro).isFalse();
            }
        }
    }

    @Test
    @DisplayName("Solo pendiente y confirmado ocupan la agenda")
    void estadosActivos() {
        assertThat(ACTIVOS).containsExactlyInAnyOrder(PENDIENTE, CONFIRMADO);
    }
}
