package dev.javacadabra.reservasviaje.reserva.infraestructura.adaptador.entrada.camunda;

import dev.javacadabra.reservasviaje.reserva.aplicacion.dto.entrada.ReservarCocheDTO;
import dev.javacadabra.reservasviaje.reserva.aplicacion.dto.salida.ReservaCocheRespuestaDTO;
import dev.javacadabra.reservasviaje.reserva.aplicacion.puerto.entrada.ReservarCocheCasoUso;
import io.camunda.client.api.response.ActivatedJob;
import io.camunda.client.annotation.JobWorker;
import io.camunda.client.exception.BpmnError;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * Worker de Camunda para procesar la tarea de reserva de coche de alquiler.
 * Escucha el task type "reservar-coche" del proceso BPMN y ejecuta la lógica
 * de negocio delegando en el servicio de aplicación correspondiente.
 *
 * <p>Este worker forma parte del subproceso de Pagos y se ejecuta en paralelo
 * con las Pagos de vuelo y hotel.</p>
 *
 * @see ReservarCocheCasoUso
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class ReservaCocheWorker {

    private final ReservarCocheCasoUso reservarCocheCasoUso;

    /**
     * Procesa la tarea de reservar un coche de alquiler.
     *
     * <p>Variables de entrada esperadas del proceso:
     * <ul>
     *   <li>clienteId (String): ID del cliente</li>
     *   <li>empresaAlquiler (String): Nombre de la empresa de alquiler</li>
     *   <li>modeloCoche (String): Modelo del coche</li>
     *   <li>categoriaCoche (String): Categoría del coche (ECONOMICO, COMPACTO, SUV, etc.)</li>
     *   <li>ubicacionRecogida (String): Ubicación donde se recoge el coche</li>
     *   <li>ubicacionDevolucion (String): Ubicación donde se devuelve el coche</li>
     *   <li>fechaRecogida (String): Fecha y hora de recogida en formato ISO</li>
     *   <li>fechaDevolucion (String): Fecha y hora de devolución en formato ISO</li>
     *   <li>precioCoche (Double): Precio total del alquiler</li>
     *   <li>codigoMoneda (String, opcional): Código de moneda (por defecto EUR)</li>
     *   <li>observacionesCoche (String, opcional): Observaciones adicionales</li>
     * </ul>
     * </p>
     *
     * <p>Variables de salida devueltas al proceso:
     * <ul>
     *   <li>reservaCocheId (String): ID de la reserva creada</li>
     *   <li>reservaCocheExitosa (Boolean): true si la reserva fue exitosa</li>
     *   <li>codigoConfirmacionCoche (String): Código de confirmación de la reserva del coche</li>
     *   <li>precioCocheFinal (Double): Precio final de la reserva</li>
     *   <li>diasAlquiler (Integer): Número de días de alquiler</li>
     * </ul>
     * </p>
     *
     * @param job Job activado de Zeebe con las variables del proceso
     * @return Mapa con las variables de salida para el proceso
     * @throws BpmnError Si ocurre un error durante la reserva
     */
    @JobWorker(type = "reservar-coche", autoComplete = true)
    public Map<String, Object> reservarCoche(ActivatedJob job) {
        Map<String, Object> variables = job.getVariablesAsMap();

        log.info("🚀 Iniciando worker de reserva de coche - Job Key: {}", job.getKey());
        log.debug("🔍 Variables recibidas: {}", variables.keySet());

        try {
            // 1. Validar variables requeridas
            validarVariablesRequeridas(variables);

            // 2. Mapear variables de Camunda a DTO
            ReservarCocheDTO dto = mapearADTO(variables);

            log.info("🚗 Procesando reserva de coche {} de {} para cliente: {}",
                    dto.modeloCoche(), dto.empresaAlquiler(), dto.clienteId());

            // 3. Ejecutar caso de uso
            ReservaCocheRespuestaDTO respuesta = reservarCocheCasoUso.ejecutar(dto);

            log.info("✅ Reserva de coche completada exitosamente - ID: {}",
                    respuesta.reservaId());

            // 4. Preparar variables de salida
            Map<String, Object> resultado = Map.of(
                    "reservaCocheId", respuesta.reservaId(),
                    "reservaCocheExitosa", true,
                    "codigoConfirmacionCoche", respuesta.codigoConfirmacion() != null
                            ? respuesta.codigoConfirmacion()
                            : "",
                    "precioCocheFinal", respuesta.precio().doubleValue(),
                    "diasAlquiler", respuesta.diasAlquiler(),
                    "estadoReservaCoche", respuesta.estado()
            );

            log.info("📤 Variables de salida preparadas: {}", resultado);

            return resultado;

        } catch (IllegalArgumentException e) {
            log.error("❌ Error de validación en reserva de coche: {}", e.getMessage());
            String motivo = "Error de validación en los datos del coche: " + e.getMessage();
            throw BpmnError.bpmnError(
                    "ERROR_VALIDACION_COCHE",
                    motivo,
                    Map.of("motivoFallo", motivo)
            );

        } catch (Exception e) {
            log.error("❌ Error inesperado al procesar reserva de coche: {}",
                    e.getMessage(), e);
            String motivo = "Error al procesar la reserva de coche: " + e.getMessage();
            throw BpmnError.bpmnError(
                    "ERROR_RESERVA_COCHE",
                    motivo,
                    Map.of("motivoFallo", motivo)
            );
        }
    }

    /**
     * Valida que todas las variables requeridas estén presentes en el job.
     *
     * @param variables Variables del proceso
     * @throws IllegalArgumentException Si falta alguna variable requerida
     */
    private void validarVariablesRequeridas(Map<String, Object> variables) {
        String[] camposRequeridos = {
                "clienteId", "empresaAlquiler", "modeloCoche", "categoriaCoche",
                "ubicacionRecogida", "ubicacionDevolucion",
                "fechaRecogida", "fechaDevolucion", "precioCoche"
        };

        for (String campo : camposRequeridos) {
            if (!variables.containsKey(campo) || variables.get(campo) == null) {
                throw new IllegalArgumentException(
                        "El campo requerido '" + campo + "' no está presente o es nulo"
                );
            }
        }

        log.debug("✅ Validación de variables requeridas completada");
    }

    /**
     * Mapea las variables del proceso de Camunda a un DTO de entrada.
     *
     * @param variables Variables del proceso
     * @return DTO con los datos para crear la reserva
     */
    private ReservarCocheDTO mapearADTO(Map<String, Object> variables) {
        try {
            // Mapear fechas
            LocalDateTime fechaRecogida = parseDateTime(variables.get("fechaRecogida"));
            LocalDateTime fechaDevolucion = parseDateTime(variables.get("fechaDevolucion"));

            // Validar que la fecha de devolución sea posterior a la de recogida
            if (!fechaDevolucion.isAfter(fechaRecogida)) {
                throw new IllegalArgumentException(
                        "La fecha de devolución debe ser posterior a la fecha de recogida"
                );
            }

            // Crear DTO
            return new ReservarCocheDTO(
                    (String) variables.get("clienteId"),
                    (String) variables.get("empresaAlquiler"),
                    (String) variables.get("modeloCoche"),
                    (String) variables.get("categoriaCoche"),
                    (String) variables.get("ubicacionRecogida"),
                    (String) variables.get("ubicacionDevolucion"),
                    fechaRecogida,
                    fechaDevolucion,
                    convertirABigDecimal(variables.get("precioCoche")),
                    (String) variables.getOrDefault("codigoMoneda", "EUR"),
                    (String) variables.get("observacionesCoche"),
                    (String) variables.get("codigoConfirmacionCoche")
            );

        } catch (IllegalArgumentException e) {
            throw e; // Re-lanzar excepciones de validación
        } catch (Exception e) {
            log.error("❌ Error al mapear variables a DTO: {}", e.getMessage());
            throw new IllegalArgumentException(
                    "Error al procesar los datos del coche: " + e.getMessage(), e
            );
        }
    }

    /**
     * Convierte un objeto a BigDecimal de forma segura.
     *
     * @param valor Valor a convertir (puede ser Double, Integer, String, etc.)
     * @return BigDecimal equivalente
     */
    private BigDecimal convertirABigDecimal(Object valor) {
        if (valor == null) {
            throw new IllegalArgumentException("El precio no puede ser nulo");
        }

        if (valor instanceof BigDecimal) {
            return (BigDecimal) valor;
        } else if (valor instanceof Number) {
            return BigDecimal.valueOf(((Number) valor).doubleValue());
        } else if (valor instanceof String) {
            return new BigDecimal((String) valor);
        }

        throw new IllegalArgumentException(
                "No se puede convertir el precio a BigDecimal: " + valor.getClass()
        );
    }

    /**
     * Parsea una fecha-hora desde diferentes formatos posibles.
     * <p>
     * CORREGIDO: Ahora soporta el formato con offset de Camunda.
     * Formatos soportados:
     * - "2025-05-20T12:00+02:00" (formato de Camunda con offset)
     * - "2025-05-20T12:00:00" (formato ISO sin offset)
     * - LocalDateTime directo
     *
     * @param fechaObj Objeto que contiene la fecha (String ISO o LocalDateTime)
     * @return LocalDateTime parseado
     * @throws IllegalArgumentException Si el formato no es válido
     */
    private LocalDateTime parseDateTime(Object fechaObj) {
        if (fechaObj == null) {
            throw new IllegalArgumentException("La fecha no puede ser nula");
        }

        if (fechaObj instanceof LocalDateTime) {
            return (LocalDateTime) fechaObj;
        }

        if (fechaObj instanceof String) {
            String fechaStr = (String) fechaObj;

            try {
                // Intentar parsear con offset (formato de Camunda)
                // "2025-05-20T12:00+02:00" → OffsetDateTime → LocalDateTime
                OffsetDateTime offsetDateTime = OffsetDateTime.parse(fechaStr);
                return offsetDateTime.toLocalDateTime();

            } catch (DateTimeParseException e) {
                // Si falla, intentar parsear como LocalDateTime estándar
                // "2025-05-20T12:00:00" (sin offset)
                try {
                    return LocalDateTime.parse(fechaStr);
                } catch (DateTimeParseException e2) {
                    throw new IllegalArgumentException(
                            "Formato de fecha no válido. Se esperaba ISO 8601 con o sin offset. " +
                            "Recibido: " + fechaStr, e2
                    );
                }
            }
        }

        throw new IllegalArgumentException(
                "Formato de fecha no soportado: " + fechaObj.getClass()
        );
    }

}

