package dev.javacadabra.reservasviaje.reserva.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.reserva.aplicacion.puerto.entrada.ReservarVueloCasoUso;
import dev.javacadabra.reservasviaje.reserva.dominio.excepcion.ReservaInvalidaException;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.annotation.VariablesAsType;
import io.camunda.client.exception.BpmnError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.util.Map;

/**
 * Solo los errores de validación salen como {@link BpmnError}. Los demás se propagan para que Camunda reintente a los 10 s.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReservaVueloWorker {

    private final ReservarVueloCasoUso reservarVuelo;

    @JobWorker(type = "reservar-vuelo", retryBackoff = 10_000)
    public VueloReservado reservar(@VariablesAsType SolicitudVuelo solicitud) {
        try {
            var reserva = reservarVuelo.ejecutar(solicitud.aDto());
            return new VueloReservado(reserva.reservaId(), reserva.precio());
        } catch (IllegalArgumentException | DateTimeException | ReservaInvalidaException e) {
            log.warn("❌ Error de validación en reserva de vuelo: {}", e.getMessage());
            String motivo = "Error de validación en los datos del vuelo: " + e.getMessage();
            throw BpmnError.bpmnError("ERROR_VALIDACION_VUELO", motivo, Map.of("motivoFallo", motivo));
        }
    }

    public record VueloReservado(String reservaVueloId, BigDecimal precioVueloFinal) {}
}
