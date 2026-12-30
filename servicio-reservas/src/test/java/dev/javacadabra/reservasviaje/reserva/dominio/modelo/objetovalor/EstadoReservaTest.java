package dev.javacadabra.reservasviaje.reserva.dominio.modelo.objetovalor;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.EnumSource.Mode;

@DisplayName("Una reserva")
class EstadoReservaTest {

    @ParameterizedTest
    @EnumSource(names = {"PENDIENTE", "EN_PROCESO", "CONFIRMADA"})
    @DisplayName("se puede cancelar")
    void se_puede_cancelar(EstadoReserva estado) {
        assertThat(estado.permiteCancelacion()).isTrue();
    }

    @ParameterizedTest
    @EnumSource(mode = Mode.EXCLUDE, names = {"PENDIENTE", "EN_PROCESO", "CONFIRMADA"})
    @DisplayName("ya no se puede cancelar")
    void ya_no_se_puede_cancelar(EstadoReserva estado) {
        assertThat(estado.permiteCancelacion()).isFalse();
    }
}
