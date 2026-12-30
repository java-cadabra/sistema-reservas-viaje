package dev.javacadabra.reservasviaje.reserva.aplicacion.dto.entrada;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@ToString(onlyExplicitlyIncluded = true)
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IniciarReservaDTO {

    @NotBlank
    @ToString.Include
    private String clienteId;

    @ToString.Include
    private String origen;

    @NotBlank
    @ToString.Include
    private String destino;

    @NotBlank
    @ToString.Include
    private String fechaInicio;

    @NotBlank
    @ToString.Include
    private String fechaFin;

    @Min(1)
    @Max(10)
    @ToString.Include
    private int numeroPasajeros;

    @NotBlank
    private String emailContacto;

    @NotBlank
    private String telefonoContacto;
}
