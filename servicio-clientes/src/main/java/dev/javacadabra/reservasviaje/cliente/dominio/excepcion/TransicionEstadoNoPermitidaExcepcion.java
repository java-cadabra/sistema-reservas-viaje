package dev.javacadabra.reservasviaje.cliente.dominio.excepcion;

import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.EstadoCliente;

/**
 * Excepción lanzada cuando una reserva pide un estado al que el cliente no puede pasar.
 */
public class TransicionEstadoNoPermitidaExcepcion extends ClienteDominioExcepcion {

    public TransicionEstadoNoPermitidaExcepcion(EstadoCliente actual, EstadoCliente destino, String reservaId) {
        super(String.format("Transición de estado no permitida: %s → %s (reserva %s)", actual, destino, reservaId));
    }
}
