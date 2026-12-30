package dev.javacadabra.reservasviaje.reserva.dominio.modelo.objetovalor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Un precio")
class PrecioReservaTest {

    private static final PrecioReserva CIEN_EUROS = euros("100");

    @ParameterizedTest(name = "de {0} € con un {1} % se queda en {2} €")
    @CsvSource({
            "100, 0,    100.00",
            "100, 10,    90.00",
            "100, 12.5,  87.50",
            "100, 100,    0.00"
    })
    @DisplayName("aplica el descuento")
    void aplica_el_descuento(BigDecimal precio, BigDecimal porcentaje, BigDecimal esperado) {
        PrecioReserva rebajado = PrecioReserva.de(precio).aplicarDescuento(porcentaje);

        assertThat(rebajado.getMonto()).isEqualTo(esperado);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "100.01"})
    @DisplayName("no admite un descuento imposible")
    void no_admite_un_descuento_imposible(BigDecimal porcentaje) {
        assertThatIllegalArgumentException().isThrownBy(() -> CIEN_EUROS.aplicarDescuento(porcentaje))
                .withMessage("El porcentaje debe estar entre 0 y 100");
    }

    @Test
    @DisplayName("es igual a otro con la misma cantidad y moneda")
    void es_igual_a_otro_con_la_misma_cantidad() {
        assertThat(euros("100.0")).isEqualTo(CIEN_EUROS);
    }

    @Test
    @DisplayName("es distinto en otra moneda")
    void es_distinto_en_otra_moneda() {
        assertThat(PrecioReserva.de(new BigDecimal("100"), "USD")).isNotEqualTo(CIEN_EUROS);
    }

    @Test
    @DisplayName("no se suma con otra moneda")
    void no_se_suma_con_otra_moneda() {
        PrecioReserva dolares = PrecioReserva.de(new BigDecimal("100"), "USD");

        assertThatIllegalArgumentException().isThrownBy(() -> CIEN_EUROS.sumar(dolares))
                .withMessage("Las monedas no coinciden: EUR vs USD");
    }

    private static PrecioReserva euros(String cantidad) {
        return PrecioReserva.de(new BigDecimal(cantidad));
    }
}
