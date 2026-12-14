package dev.javacadabra.reservasviaje.cliente.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.cliente.aplicacion.servicio.ClienteServicio;
import dev.javacadabra.reservasviaje.cliente.dominio.excepcion.ClienteBloqueadoExcepcion;
import dev.javacadabra.reservasviaje.cliente.dominio.excepcion.ClienteInactivoExcepcion;
import dev.javacadabra.reservasviaje.cliente.dominio.excepcion.ClienteNoEncontradoExcepcion;
import dev.javacadabra.reservasviaje.cliente.dominio.excepcion.TransicionEstadoNoPermitidaExcepcion;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.EstadoCliente;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.exception.BpmnError;
import io.camunda.client.exception.JobError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.CannotCreateTransactionException;

import java.time.Duration;
import java.util.Map;

/**
 * Worker de Camunda que actualiza el estado de un cliente.
 *
 * <p>Este worker es genérico y puede actualizar el estado del cliente según
 * el valor recibido en la variable de proceso {@code estadoCliente}.
 *
 * <p><strong>Variables de entrada esperadas:</strong>
 * <ul>
 *   <li>{@code clienteId} (String) - ID del cliente a actualizar (UUID)</li>
 *   <li>{@code estadoCliente} (String) - Estado destino (EN_PROCESO_RESERVA o RESERVA_CONFIRMADA)</li>
 *   <li>{@code reservaId} (String) - ID de la reserva asociada</li>
 * </ul>
 *
 * <p><strong>Variables de salida:</strong>
 * <ul>
 *   <li>{@code estadoActualizado} (Boolean) - true si se actualizó correctamente</li>
 *   <li>{@code estadoAnterior} (String) - estado previo del cliente</li>
 *   <li>{@code estadoCliente} (String) - estado actual del cliente</li>
 * </ul>
 *
 * <p><strong>Errores BPMN que puede lanzar:</strong>
 * <ul>
 *   <li>{@code ERROR_CLIENTE_NO_ENCONTRADO} - Cliente no existe</li>
 *   <li>{@code ERROR_CLIENTE_BLOQUEADO} - Cliente está bloqueado</li>
 *   <li>{@code ERROR_CLIENTE_INACTIVO} - Cliente está inactivo</li>
 *   <li>{@code ERROR_ESTADO_INVALIDO} - Estado proporcionado no es válido</li>
 *   <li>{@code ERROR_TRANSICION_INVALIDA} - Transición de estado no permitida</li>
 *   <li>{@code ERROR_DATOS_ENTRADA} - Faltan datos obligatorios</li>
 * </ul>
 *
 * <p><strong>Transiciones de estado soportadas:</strong>
 * <ul>
 *   <li>ACTIVO → EN_PROCESO_RESERVA (iniciarProcesoReserva)</li>
 *   <li>EN_PROCESO_RESERVA → RESERVA_CONFIRMADA (confirmarReserva)</li>
 *   <li>RESERVA_CONFIRMADA → ACTIVO (finalizarReserva)</li>
 *   <li>EN_PROCESO_RESERVA → ACTIVO (cancelarProcesoReserva, al compensar)</li>
 * </ul>
 *
 * <p>Los fallos técnicos no se convierten en errores BPMN: se reintentan y, si persisten, abren un incidente.
 *
 * @author javacadabra
 * @version 1.0.0
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ActualizarEstadoClienteWorker {

    private static final Duration ESPERA_REINTENTO = Duration.ofSeconds(10);

    private final ClienteServicio clienteServicio;

    /**
     * Procesa la actualización del estado del cliente.
     *
     * @param job job activado por Camunda
     * @return mapa con variables de salida
     * @throws BpmnError si el resultado es un error de negocio
     */
    @JobWorker(type = "actualizar-estado-cliente", autoComplete = true)
    public Map<String, Object> actualizarEstado(ActivatedJob job) {

        log.info("🔄 Iniciando actualización de estado de cliente - Job: {}", job.getKey());

        try {
            // 1. Extraer variables de entrada
            Map<String, Object> variables = job.getVariablesAsMap();

            String clienteId = extraerClienteId(variables);
            String nuevoEstado = extraerNuevoEstado(variables);
            String reservaId = extraerReservaId(variables);

            log.info("🔍 Actualizando estado de cliente: {} → Estado nuevo: {} - Reserva: {}",
                    clienteId, nuevoEstado, reservaId);

            // 2. Validar que el estado sea válido
            validarEstado(nuevoEstado);

            // 3. Aplicar el estado (idempotente: Zeebe puede entregar el job más de una vez)
            String estadoAnterior = clienteServicio
                    .aplicarEstadoDeReserva(clienteId, EstadoCliente.valueOf(nuevoEstado), reservaId)
                    .name();

            log.info("✅ Estado de cliente actualizado correctamente: {} - {} → {}",
                    clienteId, estadoAnterior, nuevoEstado);

            // 4. Retornar variables de salida
            return Map.of(
                    "estadoActualizado", true,
                    "estadoAnterior", estadoAnterior,
                    "estadoCliente", nuevoEstado
            );

        } catch (ClienteNoEncontradoExcepcion e) {
            log.error("❌ Cliente no encontrado: {}", e.getMessage());
            throw BpmnError.bpmnError(
                    "ERROR_CLIENTE_NO_ENCONTRADO",
                    "El cliente especificado no existe: " + e.getMessage(),
                    Map.of("estadoActualizado", false)
            );

        } catch (ClienteBloqueadoExcepcion e) {
            log.error("❌ Cliente bloqueado: {}", e.getMessage());
            throw BpmnError.bpmnError(
                    "ERROR_CLIENTE_BLOQUEADO",
                    "No se puede actualizar el estado de un cliente bloqueado: " + e.getMessage(),
                    Map.of("estadoActualizado", false)
            );

        } catch (ClienteInactivoExcepcion e) {
            log.error("❌ Cliente inactivo: {}", e.getMessage());
            throw BpmnError.bpmnError(
                    "ERROR_CLIENTE_INACTIVO",
                    "No se puede actualizar el estado de un cliente inactivo: " + e.getMessage(),
                    Map.of("estadoActualizado", false)
            );

        } catch (IllegalArgumentException e) {
            log.error("❌ Datos de entrada inválidos: {}", e.getMessage());
            throw BpmnError.bpmnError(
                    "ERROR_DATOS_ENTRADA",
                    "Error en los datos de entrada: " + e.getMessage(),
                    Map.of("estadoActualizado", false)
            );

        } catch (TransicionEstadoNoPermitidaExcepcion e) {
            log.error("❌ {}", e.getMessage());
            throw BpmnError.bpmnError(
                    "ERROR_TRANSICION_INVALIDA",
                    e.getMessage(),
                    Map.of("estadoActualizado", false)
            );

        } catch (TransientDataAccessException | DataAccessResourceFailureException
                 | CannotCreateTransactionException e) {
            // Fallo pasajero de la base de datos: reintentar con espera. Cualquier otro fallo se
            // propaga: Zeebe reintenta el job y, al agotar los reintentos, abre un incidente.
            log.warn("⚠️ Base de datos no disponible, se reintentará: {}", e.getMessage());
            throw JobError.jobError("Base de datos no disponible: " + e.getMessage(), null, null, ESPERA_REINTENTO, e);
        }
    }

    /**
     * Extrae el ID del cliente de las variables del proceso.
     *
     * @param variables variables del proceso
     * @return ID del cliente (UUID String)
     * @throws IllegalArgumentException si el clienteId no está presente o es inválido
     */
    private String extraerClienteId(Map<String, Object> variables) {
        if (!variables.containsKey("clienteId")) {
            throw new IllegalArgumentException("La variable 'clienteId' es obligatoria");
        }

        Object clienteIdObj = variables.get("clienteId");

        if (clienteIdObj == null) {
            throw new IllegalArgumentException("El 'clienteId' no puede ser nulo");
        }

        String clienteId = clienteIdObj.toString().trim();

        if (StringUtils.isBlank(clienteId)) {
            throw new IllegalArgumentException("El 'clienteId' no puede estar vacío");
        }

        return clienteId;
    }

    /**
     * Extrae el nuevo estado de las variables del proceso.
     *
     * @param variables variables del proceso
     * @return nuevo estado del cliente
     * @throws IllegalArgumentException si el estadoCliente no está presente o es vacío
     */
    private String extraerNuevoEstado(Map<String, Object> variables) {
        if (!variables.containsKey("nuevoEstado")) {
            throw new IllegalArgumentException("La variable 'nuevoEstado' es obligatoria");
        }

        String estadoCliente = variables.get("nuevoEstado").toString();

        if (StringUtils.isBlank(estadoCliente)) {
            throw new IllegalArgumentException("El 'estadoCliente' no puede estar vacío");
        }

        return estadoCliente.trim();
    }

    /**
     * Extrae el ID de la reserva de las variables del proceso.
     *
     * @param variables variables del proceso
     * @return ID de la reserva
     * @throws IllegalArgumentException si el reservaId no está presente o es vacío
     */
    private String extraerReservaId(Map<String, Object> variables) {
        if (!variables.containsKey("reservaId")) {
            throw new IllegalArgumentException("La variable 'reservaId' es obligatoria");
        }

        String reservaId = variables.get("reservaId").toString();

        if (StringUtils.isBlank(reservaId)) {
            throw new IllegalArgumentException("El 'reservaId' no puede estar vacío");
        }

        return reservaId.trim();
    }

    /**
     * Valida que el estado proporcionado sea un valor válido del enum EstadoCliente.
     *
     * @param estadoCliente estado a validar
     * @throws IllegalArgumentException si el estado no es válido
     */
    private void validarEstado(String estadoCliente) {
        try {
            EstadoCliente.valueOf(estadoCliente);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    String.format("El estado '%s' no es válido. Estados permitidos: %s",
                            estadoCliente,
                            String.join(", ", obtenerEstadosPermitidos()))
            );
        }
    }

    /**
     * Obtiene la lista de estados permitidos en este worker.
     *
     * @return array de estados permitidos
     */
    private String[] obtenerEstadosPermitidos() {
        return new String[]{"EN_PROCESO_RESERVA", "RESERVA_CONFIRMADA", "ACTIVO"};
    }
}