package dev.javacadabra.reservasviaje.reserva.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.reserva.aplicacion.puerto.salida.EventoPublicadorPuerto;
import dev.javacadabra.reservasviaje.reserva.aplicacion.puerto.salida.ReservaVueloPuerto;
import dev.javacadabra.reservasviaje.reserva.aplicacion.servicio.ReservaVueloServicio;
import dev.javacadabra.reservasviaje.reserva.dominio.modelo.agregado.ReservaVuelo;
import io.camunda.client.exception.BpmnError;
import io.camunda.client.impl.CamundaObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataAccessResourceFailureException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReservaVueloWorkerTest {

    private final ReservaVueloPuerto puerto = mock(ReservaVueloPuerto.class);
    private final ReservaVueloWorker worker = new ReservaVueloWorker(
            new ReservaVueloServicio(puerto, mock(EventoPublicadorPuerto.class)));

    @Test
    @DisplayName("Reserva el vuelo y devuelve solo el id y el precio")
    void reserva() {
        when(puerto.guardar(any())).thenAnswer(llamada -> llamada.getArgument(0));

        var resultado = worker.reservar(solicitudCon("codigoMoneda", "USD"));

        var guardada = ArgumentCaptor.forClass(ReservaVuelo.class);
        verify(puerto).guardar(guardada.capture());
        assertThat(resultado.reservaVueloId()).isEqualTo(guardada.getValue().getReservaId().getValor());
        assertThat(resultado.precioVueloFinal()).isEqualByComparingTo("199.90");
        assertThat(guardada.getValue().getPrecio().getCodigoMoneda()).isEqualTo("USD");
    }

    @ParameterizedTest
    @ValueSource(strings = {"clienteId", "numeroVuelo", "aerolinea", "origen", "destino",
            "fechaSalida", "fechaLlegada", "clase", "precioVuelo", "pasajeros"})
    @DisplayName("Si falta un dato obligatorio, es un error de negocio")
    void faltaUnDato(String campo) {
        assertErrorDeValidacion(solicitudCon(campo, null));
    }

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource({"destino, Madrid", "fechaSalida, mañana", "precioVuelo, 0", "precioVuelo, -1", "codigoMoneda, EURO"})
    @DisplayName("Un dato no válido es un error de negocio")
    void datoNoValido(String campo, String valor) {
        assertErrorDeValidacion(solicitudCon(campo, valor));
    }

    @Test
    @DisplayName("Sin pasajeros, motivoFallo explica el error (caso de uso 6)")
    void sinPasajeros() {
        assertThatThrownBy(() -> worker.reservar(solicitudCon("pasajeros", List.of())))
                .isInstanceOfSatisfying(BpmnError.class, error -> assertThat(error.getErrorMessage()).isEqualTo(
                        "Error de validación en los datos del vuelo: La lista de pasajeros no puede estar vacía"));
    }

    @Test
    @DisplayName("Un pasajero sin fecha de nacimiento es un error de negocio")
    void pasajeroSinFechaDeNacimiento() {
        assertErrorDeValidacion(solicitudCon("pasajeros", List.of(Map.of("nombre", "María"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2099-05-20T12:00+02:00", "2099-05-20T12:00:00+02:00", "2099-05-20T12:00:00"})
    @DisplayName("Las fechas se aceptan con y sin desfase horario")
    void formatosDeFecha(String fecha) {
        assertThat(solicitudCon("fechaSalida", fecha).aDto().fechaSalida())
                .isEqualTo(LocalDateTime.of(2099, 5, 20, 12, 0));
    }

    @Test
    @DisplayName("Un fallo técnico se propaga para que Camunda reintente")
    void falloTecnico() {
        when(puerto.guardar(any())).thenThrow(new DataAccessResourceFailureException("sin conexión"));

        assertThatThrownBy(() -> worker.reservar(solicitudCon("codigoMoneda", null)))
                .isInstanceOf(DataAccessResourceFailureException.class);
    }

    private void assertErrorDeValidacion(SolicitudVuelo solicitud) {
        assertThatThrownBy(() -> worker.reservar(solicitud))
                .isInstanceOfSatisfying(BpmnError.class,
                        error -> assertThat(error.getErrorCode()).isEqualTo("ERROR_VALIDACION_VUELO"));
    }

    private SolicitudVuelo solicitudCon(String campo, Object valor) {
        var json = new CamundaObjectMapper();
        Map<String, Object> variables = new HashMap<>(Map.of(
                "clienteId", "cliente-1", "numeroVuelo", "IB3100", "aerolinea", "Iberia",
                "origen", "Madrid", "destino", "Lisboa", "clase", "ECONOMICA",
                "fechaSalida", "2099-05-20T12:00+02:00", "fechaLlegada", "2099-05-20T13:20+01:00",
                "precioVuelo", 199.9,
                "pasajeros", List.of(Map.of("nombre", "María", "apellidos", "González",
                        "numeroDocumento", "23456789B", "tipoDocumento", "DNI",
                        "fechaNacimiento", "1974-12-09", "nacionalidad", "Española"))));
        variables.put(campo, valor);
        return json.fromJson(json.toJson(variables), SolicitudVuelo.class);
    }
}
