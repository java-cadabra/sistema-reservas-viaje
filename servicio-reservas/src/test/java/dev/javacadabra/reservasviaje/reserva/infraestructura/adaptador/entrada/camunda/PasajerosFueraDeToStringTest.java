package dev.javacadabra.reservasviaje.reserva.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.reserva.aplicacion.dto.entrada.ReservarVueloDTO;
import dev.javacadabra.reservasviaje.reserva.aplicacion.dto.salida.ReservaVueloRespuestaDTO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PasajerosFueraDeToStringTest {

    @ParameterizedTest
    @MethodSource("pasajeros")
    void no_escribe_los_datos_del_pasajero(Object pasajero) {
        assertThat(pasajero.toString()).doesNotContain("Ana", "Ruiz", "12345678Z", "1990");
    }

    static Stream<Object> pasajeros() {
        return Stream.of(
                new SolicitudVuelo.Pasajero("Ana", "Ruiz", "12345678Z", "DNI", "1990-01-01", "ES"),
                new ReservarVueloDTO.PasajeroDTO("Ana", "Ruiz", "12345678Z", "DNI", LocalDate.of(1990, 1, 1), "ES"),
                new ReservaVueloRespuestaDTO.PasajeroRespuestaDTO(1L, "Ana", "Ruiz", "12345678Z", "DNI"));
    }
}
