package dev.javacadabra.reservasviaje.cliente;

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

    private static final ClienteId ID = ClienteId.generar();
    private static final String EMAIL = "ana.ruiz@ejemplo.es";
    private static final String NOMBRE = "Ana";
    private static final String APELLIDOS = "Ruiz Soto";
    private static final String DNI = "12345678Z";
    private static final String TELEFONO = "600111222";
    private static final String CALLE = "Calle Mayor 7";
    private static final String NUMERO_CODIFICADO = "NDExMTExMTExMTExMTExMQ==";

    @ParameterizedTest
    @MethodSource("conDatosPersonales")
    void no_escribe_datos_personales(Object objeto) {
        assertThat(objeto.toString()).doesNotContain(
                EMAIL, NOMBRE, APELLIDOS, DNI, "1990", TELEFONO, CALLE, NUMERO_CODIFICADO);
    }

    @Test
    void el_cliente_se_identifica_por_su_id_y_su_estado() {
        assertThat(cliente().toString()).contains(ID.toString(), EstadoCliente.ACTIVO.toString());
        assertThat(clienteEntidad().toString()).contains(ID.toString());
    }

    static Stream<Object> conDatosPersonales() {
        return Stream.of(
                datosPersonales(),
                cliente(),
                clienteEntidad(),
                TarjetaCreditoEntidad.builder().id("t-1").numeroEncriptado(NUMERO_CODIFICADO).build(),
                new ClienteCreadoEvento(ID, EMAIL, NOMBRE + " " + APELLIDOS, "****678Z", EstadoCliente.ACTIVO, 1),
                new ClienteActivadoEvento(ID, EMAIL, NOMBRE + " " + APELLIDOS),
                new ClienteBloqueadoEvento(ID, EMAIL, "Impago", true),
                new ClienteDesbloqueadoEvento(ID, EMAIL, "Impago", "Pagado", "admin"),
                new DatosPersonalesActualizadosEvento(ID, EMAIL, NOMBRE + " " + APELLIDOS, Set.of("email"), true)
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
        return Cliente.reconstruir(ID, datosPersonales(), new Direccion(CALLE, "Madrid", "28001", "Madrid", "España"),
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
