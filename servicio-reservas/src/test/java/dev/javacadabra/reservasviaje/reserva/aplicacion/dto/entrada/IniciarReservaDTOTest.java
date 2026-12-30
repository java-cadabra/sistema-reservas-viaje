package dev.javacadabra.reservasviaje.reserva.aplicacion.dto.entrada;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class IniciarReservaDTOTest {

    @Test
    void el_contacto_no_sale_en_toString() {
        IniciarReservaDTO dto = IniciarReservaDTO.builder()
                .clienteId("c-1")
                .destino("Roma")
                .emailContacto("ana.ruiz@ejemplo.es")
                .telefonoContacto("600111222")
                .build();

        assertThat(dto.toString())
                .contains("c-1", "Roma")
                .doesNotContain("ana.ruiz@ejemplo.es", "600111222");
    }
}
