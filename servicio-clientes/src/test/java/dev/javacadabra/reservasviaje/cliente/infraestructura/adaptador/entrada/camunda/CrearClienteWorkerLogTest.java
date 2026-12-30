package dev.javacadabra.reservasviaje.cliente.infraestructura.adaptador.entrada.camunda;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import dev.javacadabra.reservasviaje.cliente.aplicacion.puerto.entrada.CrearClienteUseCase;
import dev.javacadabra.reservasviaje.cliente.dominio.excepcion.EmailDuplicadoExcepcion;
import io.camunda.client.api.response.ActivatedJob;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * El worker recibe el DNI, la tarjeta y el CVV: ni siquiera en DEBUG pueden salir en los logs.
 */
class CrearClienteWorkerLogTest {

    private final Logger logger = (Logger) LoggerFactory.getLogger(CrearClienteWorker.class);
    private final ListAppender<ILoggingEvent> logs = new ListAppender<>();
    private Level nivelAnterior;

    @BeforeEach
    void capturarLogs() {
        nivelAnterior = logger.getLevel();
        logger.setLevel(Level.DEBUG);
        logs.start();
        logger.addAppender(logs);
    }

    @AfterEach
    void soltarLogs() {
        logger.detachAppender(logs);
        logger.setLevel(nivelAnterior);
    }

    @Test
    void no_escribe_los_datos_que_recibe() {
        Map<String, Object> variables = new HashMap<>(Map.of(
                "dni", "12345678Z", "nombre", "Ana", "apellidos", "Ruiz Soto", "email", "ana.ruiz@ejemplo.es",
                "fechaNacimiento", "1990-01-01", "numeroTarjeta", "4111111111111111", "fechaExpiracion", "12/30",
                "cvv", "987"));
        variables.putAll(Map.of("calle", "Calle Mayor 7", "ciudad", "Madrid", "codigoPostal", "28013",
                "provincia", "Madrid", "pais", "España", "telefono", "600111222"));
        ActivatedJob job = mock(ActivatedJob.class);
        when(job.getVariablesAsMap()).thenReturn(variables);
        CrearClienteUseCase crearCliente = mock(CrearClienteUseCase.class);
        when(crearCliente.crear(any())).thenThrow(new EmailDuplicadoExcepcion("ana.ruiz@ejemplo.es"));

        Throwable error = catchThrowable(() -> new CrearClienteWorker(crearCliente).manejarCrearCliente(job));

        assertThat(error).isNotNull();
        assertThat(logs.list).extracting(ILoggingEvent::getFormattedMessage)
                .anyMatch(mensaje -> mensaje.contains("numeroTarjeta"))
                .anyMatch(mensaje -> mensaje.contains("Email duplicado"))
                .noneMatch(mensaje -> variables.values().stream().anyMatch(valor -> mensaje.contains(valor.toString())));
    }
}
