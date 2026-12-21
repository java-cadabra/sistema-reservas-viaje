package dev.javacadabra.reservasviaje.reserva.infraestructura.adaptador.entrada.camunda;

import io.camunda.client.CamundaClient;
import io.camunda.client.api.JsonMapper;
import io.camunda.client.api.command.InternalClientException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Usa el conversor de JSON que la aplicación da al cliente de Camunda, no uno creado a mano.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "camunda.client.deployment.enabled=false",
        "camunda.client.worker.defaults.enabled=false"
})
class SolicitudVueloIT {

    @MockitoBean
    private CamundaClient camundaClient;

    @Autowired
    private JsonMapper conversor;

    @Test
    @DisplayName("Convierte las variables del proceso, también las fechas, e ignora las de otras tareas")
    void convierteLasVariables() {
        var dto = conversor.fromJson("""
                {"clienteId": "cliente-1", "numeroVuelo": "IB3100", "precioVuelo": 199.9, "precioHotel": 80,
                 "fechaSalida": "2099-05-20T12:00+02:00", "fechaLlegada": "2099-05-20T13:20+01:00",
                 "pasajeros": [{"nombre": "María", "fechaNacimiento": "1974-12-09"}]}
                """, SolicitudVuelo.class).aDto();

        assertThat(dto.fechaSalida()).isEqualTo(LocalDateTime.of(2099, 5, 20, 12, 0));
        assertThat(dto.precio()).isEqualByComparingTo("199.90");
        assertThat(dto.pasajeros()).singleElement()
                .satisfies(p -> assertThat(p.fechaNacimiento()).isEqualTo(LocalDate.of(1974, 12, 9)));
    }

    @Test
    @DisplayName("Si pasajeros no es una lista de pasajeros, falla al convertir y no más adelante")
    void pasajerosDeOtroTipo() {
        assertThatThrownBy(() -> conversor.fromJson("{\"pasajeros\": [\"María\"]}", SolicitudVuelo.class))
                .isInstanceOf(InternalClientException.class);
    }
}
