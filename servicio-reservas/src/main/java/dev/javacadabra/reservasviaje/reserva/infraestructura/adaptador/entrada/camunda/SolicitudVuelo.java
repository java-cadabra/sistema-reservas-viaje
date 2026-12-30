package dev.javacadabra.reservasviaje.reserva.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.reserva.aplicacion.dto.entrada.ReservarVueloDTO;
import dev.javacadabra.reservasviaje.reserva.aplicacion.dto.entrada.ReservarVueloDTO.PasajeroDTO;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Variables del proceso que usa {@link ReservaVueloWorker}: el SDK pide a Camunda solo las que se llaman como los campos.
 * Las fechas llegan como texto porque el conversor de JSON del cliente de Camunda no admite {@code java.time}.
 */
record SolicitudVuelo(
        String clienteId, String numeroVuelo, String aerolinea,
        String origen, String destino, String clase,
        String fechaSalida, String fechaLlegada,
        BigDecimal precioVuelo, String codigoMoneda, List<Pasajero> pasajeros,
        String observacionesVuelo, String codigoConfirmacionVuelo) {

    record Pasajero(String nombre, String apellidos, String numeroDocumento,
                    String tipoDocumento, String fechaNacimiento, String nacionalidad) {
        /**
         * Sin datos personales, para que no acaben en los logs.
         */
        @Override
        public String toString() {
            return "Pasajero[datos ocultos]";
        }


        private PasajeroDTO aDto() {
            return new PasajeroDTO(nombre, apellidos, numeroDocumento, tipoDocumento,
                    LocalDate.parse(exigir("fechaNacimiento", fechaNacimiento)), nacionalidad);
        }
    }

    ReservarVueloDTO aDto() {
        if (exigir("pasajeros", pasajeros).isEmpty()) {
            throw new IllegalArgumentException("La lista de pasajeros no puede estar vacía");
        }
        return new ReservarVueloDTO(
                exigir("clienteId", clienteId), numeroVuelo, aerolinea, origen, destino,
                fecha("fechaSalida", fechaSalida), fecha("fechaLlegada", fechaLlegada),
                clase, precioVuelo, codigoMoneda,
                pasajeros.stream().map(Pasajero::aDto).toList(),
                observacionesVuelo, codigoConfirmacionVuelo);
    }

    private static LocalDateTime fecha(String campo, String valor) {
        return LocalDateTime.parse(exigir(campo, valor), DateTimeFormatter.ISO_DATE_TIME);
    }

    private static <T> T exigir(String campo, T valor) {
        if (valor == null) {
            throw new IllegalArgumentException("El campo requerido '" + campo + "' no está presente o es nulo");
        }
        return valor;
    }
}
