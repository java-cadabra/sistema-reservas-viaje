package dev.javacadabra.reservasviaje.cliente.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.cliente.dominio.modelo.agregado.Cliente;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.ClienteId;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.EstadoCliente;
import dev.javacadabra.reservasviaje.cliente.dominio.repositorio.ClienteRepositorio;
import io.camunda.client.api.response.ActivatedJob;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Recorre los estados de una reserva contra H2, con el cliente ACTIVO de data.sql y sin conectar con Camunda.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"camunda.client.enabled=false", "spring.datasource.url=jdbc:h2:mem:cliente_it"})
class ActualizarEstadoClienteWorkerIT {

    private static final String CLIENTE_ACTIVO = "123e4567-e89b-12d3-a456-426655440000";

    @Autowired
    private ActualizarEstadoClienteWorker worker;

    @Autowired
    private ClienteRepositorio repositorio;

    @Test
    @DisplayName("Cada paso entregado dos veces deja al cliente libre para otra reserva")
    void reservaCompletaConReentregas() {
        entregarDosVeces(EstadoCliente.EN_PROCESO_RESERVA, "reserva-1");
        assertThat(cliente().getReservaEnCurso()).isEqualTo("reserva-1");

        entregarDosVeces(EstadoCliente.RESERVA_CONFIRMADA, "reserva-1");
        assertThat(cliente().getReservaEnCurso()).isEqualTo("reserva-1");

        entregarDosVeces(EstadoCliente.ACTIVO, "reserva-1");
        assertThat(cliente().getReservaEnCurso()).isNull();

        entregarDosVeces(EstadoCliente.EN_PROCESO_RESERVA, "reserva-2");
        worker.actualizarEstado(job(EstadoCliente.ACTIVO, "reserva-1"));
        assertThat(cliente().getEstado()).isEqualTo(EstadoCliente.EN_PROCESO_RESERVA);
        assertThat(cliente().getReservaEnCurso()).isEqualTo("reserva-2");
    }

    private void entregarDosVeces(EstadoCliente destino, String reservaId) {
        ActivatedJob job = job(destino, reservaId);
        worker.actualizarEstado(job);
        worker.actualizarEstado(job);
        assertThat(cliente().getEstado()).isEqualTo(destino);
    }

    private Cliente cliente() {
        return repositorio.findById(ClienteId.de(CLIENTE_ACTIVO)).orElseThrow();
    }

    private ActivatedJob job(EstadoCliente destino, String reservaId) {
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getVariablesAsMap()).thenReturn(Map.of(
                "clienteId", CLIENTE_ACTIVO,
                "nuevoEstado", destino.name(),
                "reservaId", reservaId));
        return job;
    }
}
