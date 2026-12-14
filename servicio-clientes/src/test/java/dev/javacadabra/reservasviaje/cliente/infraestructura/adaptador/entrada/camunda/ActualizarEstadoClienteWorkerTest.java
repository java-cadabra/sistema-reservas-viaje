package dev.javacadabra.reservasviaje.cliente.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.cliente.aplicacion.mapper.ClienteMapper;
import dev.javacadabra.reservasviaje.cliente.aplicacion.mapper.TarjetaCreditoMapper;
import dev.javacadabra.reservasviaje.cliente.aplicacion.servicio.ClienteServicio;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.agregado.Cliente;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.ClienteId;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.EstadoCliente;
import dev.javacadabra.reservasviaje.cliente.dominio.repositorio.ClienteRepositorio;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.exception.BpmnError;
import io.camunda.client.exception.JobError;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.dao.DataAccessResourceFailureException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Zeebe entrega cada job al menos una vez: repetirlo no puede cambiar el resultado.
 */
class ActualizarEstadoClienteWorkerTest {

    private static final String RESERVA = "reserva-1";
    private static final String OTRA_RESERVA = "reserva-2";

    private final ClienteId clienteId = ClienteId.generar();
    private final ClienteRepositorio repositorio = mock(ClienteRepositorio.class);
    private final ActualizarEstadoClienteWorker worker = new ActualizarEstadoClienteWorker(
            new ClienteServicio(repositorio, mock(ClienteMapper.class), mock(TarjetaCreditoMapper.class)));

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({
            "ACTIVO, EN_PROCESO_RESERVA",
            "EN_PROCESO_RESERVA, RESERVA_CONFIRMADA",
            "RESERVA_CONFIRMADA, ACTIVO",
            "EN_PROCESO_RESERVA, ACTIVO"
    })
    @DisplayName("Una reentrega deja el mismo estado y no lanza error")
    void reentrega(EstadoCliente inicial, EstadoCliente destino) {
        Cliente cliente = clienteEn(inicial, inicial == EstadoCliente.ACTIVO ? null : RESERVA);
        ActivatedJob job = job(destino, RESERVA);

        worker.actualizarEstado(job);
        Map<String, Object> resultado = worker.actualizarEstado(job);

        assertThat(cliente.getEstado()).isEqualTo(destino);
        assertThat(resultado)
                .containsEntry("estadoActualizado", true)
                .containsEntry("estadoCliente", destino.name());
    }

    @ParameterizedTest
    @CsvSource({"EN_PROCESO_RESERVA", "RESERVA_CONFIRMADA"})
    @DisplayName("Un ACTIVO atrasado no toca la reserva que otro proceso tiene en curso")
    void activoAtrasadoDeOtraReserva(EstadoCliente estado) {
        Cliente cliente = clienteEn(estado, OTRA_RESERVA);

        worker.actualizarEstado(job(EstadoCliente.ACTIVO, RESERVA));

        assertThat(cliente.getEstado()).isEqualTo(estado);
        assertThat(cliente.getReservaEnCurso()).isEqualTo(OTRA_RESERVA);
    }

    @ParameterizedTest
    @CsvSource({"EN_PROCESO_RESERVA", "RESERVA_CONFIRMADA"})
    @DisplayName("Una segunda reserva no puede usar un cliente ocupado con otra")
    void clienteOcupadoConOtraReserva(EstadoCliente destino) {
        Cliente cliente = clienteEn(EstadoCliente.EN_PROCESO_RESERVA, OTRA_RESERVA);

        assertThatThrownBy(() -> worker.actualizarEstado(job(destino, RESERVA)))
                .isInstanceOfSatisfying(BpmnError.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo("ERROR_TRANSICION_INVALIDA"));
        assertThat(cliente.getEstado()).isEqualTo(EstadoCliente.EN_PROCESO_RESERVA);
    }

    @Test
    @DisplayName("Un cliente atascado sin reserva anotada se puede liberar")
    void clienteAtascadoSinReserva() {
        Cliente cliente = clienteEn(EstadoCliente.EN_PROCESO_RESERVA, null);

        worker.actualizarEstado(job(EstadoCliente.ACTIVO, RESERVA));

        assertThat(cliente.getEstado()).isEqualTo(EstadoCliente.ACTIVO);
    }

    @ParameterizedTest
    @CsvSource({"ACTIVO", "BLOQUEADO", "INACTIVO"})
    @DisplayName("Una transición no permitida sigue siendo un error de negocio")
    void transicionNoPermitida(EstadoCliente estado) {
        clienteEn(estado, null);

        assertThatThrownBy(() -> worker.actualizarEstado(job(EstadoCliente.RESERVA_CONFIRMADA, RESERVA)))
                .isInstanceOfSatisfying(BpmnError.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo("ERROR_TRANSICION_INVALIDA"));
    }

    @Test
    @DisplayName("Si la base de datos no responde, el job se reintenta con espera")
    void falloTransitorio() {
        when(repositorio.findById(any())).thenThrow(new DataAccessResourceFailureException("sin conexión"));

        assertThatThrownBy(() -> worker.actualizarEstado(job(EstadoCliente.ACTIVO, RESERVA)))
                .isInstanceOf(JobError.class);
    }

    @Test
    @DisplayName("Un fallo inesperado se propaga y no se disfraza de error de negocio")
    void falloInesperado() {
        IllegalStateException fallo = new IllegalStateException("fallo interno");
        when(repositorio.findById(any())).thenThrow(fallo);

        assertThatThrownBy(() -> worker.actualizarEstado(job(EstadoCliente.ACTIVO, RESERVA))).isSameAs(fallo);
    }

    private Cliente clienteEn(EstadoCliente estado, String reservaEnCurso) {
        Cliente cliente = Cliente.reconstruir(
                clienteId, null, null, estado, List.of(), null, null, null, reservaEnCurso);
        when(repositorio.findById(clienteId)).thenReturn(Optional.of(cliente));
        when(repositorio.save(cliente)).thenReturn(cliente);
        return cliente;
    }

    private ActivatedJob job(EstadoCliente destino, String reservaId) {
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getVariablesAsMap()).thenReturn(Map.of(
                "clienteId", clienteId.valor(),
                "nuevoEstado", destino.name(),
                "reservaId", reservaId));
        return job;
    }
}
