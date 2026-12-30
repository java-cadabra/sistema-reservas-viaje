package dev.javacadabra.reservasviaje.cliente;

import dev.javacadabra.reservasviaje.cliente.aplicacion.dto.entrada.*;
import dev.javacadabra.reservasviaje.cliente.aplicacion.dto.salida.*;
import dev.javacadabra.reservasviaje.cliente.dominio.evento.*;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.agregado.Cliente;
import dev.javacadabra.reservasviaje.cliente.dominio.modelo.objetovalor.*;
import dev.javacadabra.reservasviaje.cliente.infraestructura.adaptador.salida.persistencia.entidad.ClienteEntidad;
import dev.javacadabra.reservasviaje.cliente.infraestructura.adaptador.salida.persistencia.entidad.TarjetaCreditoEntidad;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Los datos personales no salen en toString(), para que no acaben en los logs.
 */
class DatosPersonalesFueraDeToStringTest {

    private static final ClienteId ID = ClienteId.de("0b9f6c1e-5a43-4d7e-8f21-3c6a7b8d9e10");
    private static final String EMAIL = "ana.ruiz@ejemplo.es";
    private static final String NOMBRE = "Ana";
    private static final String APELLIDOS = "Ruiz Soto";
    private static final String DNI = "12345678Z";
    private static final String TELEFONO = "600111222";
    private static final String CALLE = "Calle Mayor 7";
    private static final String CODIGO_POSTAL = "SW1A1AA";
    private static final String NUMERO_TARJETA = "4111111111111111";
    private static final String CVV = "987";
    private static final String NUMERO_CODIFICADO = "NDExMTExMTExMTExMTExMQ==";

    @ParameterizedTest
    @MethodSource("conDatosPersonales")
    void no_escribe_datos_personales(Object objeto) {
        assertThat(objeto.toString()).doesNotContain(
                EMAIL, NOMBRE, APELLIDOS, DNI, "1990-01-01", TELEFONO, CALLE, CODIGO_POSTAL,
                NUMERO_TARJETA, NUMERO_CODIFICADO);
    }

    @Test
    void la_tarjeta_nueva_no_escribe_el_cvv() {
        assertThat(new CrearTarjetaDTO(NUMERO_TARJETA, "12/30", CVV).toString()).doesNotContain(CVV, "12/30");
    }

    @Test
    void el_cliente_se_identifica_por_su_id_y_su_estado() {
        assertThat(cliente().toString()).contains(ID.toString(), EstadoCliente.ACTIVO.toString());
        assertThat(clienteEntidad().toString()).contains(ID.toString());
    }

    static Stream<Object> conDatosPersonales() {
        CrearTarjetaDTO tarjeta = new CrearTarjetaDTO(NUMERO_TARJETA, "12/30", CVV);
        return Stream.of(
                datosPersonales(),
                cliente(),
                clienteEntidad(),
                TarjetaCreditoEntidad.builder().id("t-1").numeroEncriptado(NUMERO_CODIFICADO).build(),
                new ClienteCreadoEvento(ID, EMAIL, NOMBRE + " " + APELLIDOS, "****678Z", EstadoCliente.ACTIVO, 1),
                new ClienteActivadoEvento(ID, EMAIL, NOMBRE + " " + APELLIDOS),
                new ClienteBloqueadoEvento(ID, EMAIL, "Impago", true),
                new ClienteDesbloqueadoEvento(ID, EMAIL, "Impago", "Pagado", "admin"),
                new DatosPersonalesActualizadosEvento(ID, EMAIL, NOMBRE + " " + APELLIDOS, Set.of("email"), true),
                new DireccionActualizadaEvento(ID, "Madrid", CODIGO_POSTAL, "España", CALLE),
                new Direccion(CALLE, "Madrid", CODIGO_POSTAL, "Madrid", "España"),
                tarjeta,
                new CrearClienteDTO(DNI, NOMBRE, APELLIDOS, EMAIL, TELEFONO, LocalDate.of(1990, 1, 1),
                        CALLE, "Madrid", CODIGO_POSTAL, "Madrid", "España", tarjeta),
                new ActualizarDatosPersonalesDTO(NOMBRE, APELLIDOS, EMAIL, TELEFONO),
                new ActualizarDireccionDTO(CALLE, "Madrid", CODIGO_POSTAL, "Madrid", "España"),
                new DatosPersonalesDTO("****678Z", NOMBRE, APELLIDOS, NOMBRE + " " + APELLIDOS, EMAIL, TELEFONO,
                        LocalDate.of(1990, 1, 1), 36),
                new DireccionDTO(CALLE, "Madrid", CODIGO_POSTAL, "Madrid", "España", CALLE + ", Madrid", "Madrid, España"),
                new ClienteResumenDTO("c-1", NOMBRE + " " + APELLIDOS, EMAIL, "ACTIVO", "Activo", "Madrid", "España",
                        1, true, LocalDateTime.now())
        );
    }

    private static DatosPersonales datosPersonales() {
        return DatosPersonales.builder()
                .dni(DNI)
                .nombre(NOMBRE)
                .apellidos(APELLIDOS)
                .email(EMAIL)
                .telefono(TELEFONO)
                .fechaNacimiento(LocalDate.of(1990, 1, 1))
                .build();
    }

    private static Cliente cliente() {
        return Cliente.reconstruir(ID, datosPersonales(), new Direccion(CALLE, "Madrid", CODIGO_POSTAL, "Madrid", "España"),
                EstadoCliente.ACTIVO, List.of(), LocalDateTime.now(), LocalDateTime.now(), null, null);
    }

    private static ClienteEntidad clienteEntidad() {
        return ClienteEntidad.builder()
                .id(ID.toString())
                .dni(DNI)
                .nombre(NOMBRE)
                .apellidos(APELLIDOS)
                .email(EMAIL)
                .telefono(TELEFONO)
                .calle(CALLE)
                .build();
    }
}
