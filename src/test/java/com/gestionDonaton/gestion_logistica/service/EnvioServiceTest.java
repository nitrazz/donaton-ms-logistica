
package com.gestionDonaton.gestion_logistica.service;

import com.gestionDonaton.gestion_logistica.client.DonacionClient;
import com.gestionDonaton.gestion_logistica.dto.DonacionDTO;
import com.gestionDonaton.gestion_logistica.dto.DonacionEvent;
import com.gestionDonaton.gestion_logistica.dto.EnvioRequestDTO;
import com.gestionDonaton.gestion_logistica.dto.EnvioResponseDTO;
import com.gestionDonaton.gestion_logistica.entity.Envio;
import com.gestionDonaton.gestion_logistica.factory.EnvioFactory;
import com.gestionDonaton.gestion_logistica.repository.EnvioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EnvioServiceTest {

    @Mock
    private EnvioRepository envioRepository;

    @Mock
    private DonacionClient donacionClient;

    private EnvioService envioService;

    @BeforeEach
    void preparar() {
        envioService = new EnvioService(
                envioRepository,
                new EnvioFactory(),
                donacionClient
        );
    }

    @Test
    void planificarEnvio_DeberiaGuardarYRetornarResponse() {

        EnvioRequestDTO request = new EnvioRequestDTO();
        request.setDonacionId(1L);
        request.setCentroAcopioOrigen("Origen");
        request.setDestino("Destino");
        request.setTipoTransporte("TERRESTRE");

        simularGuardado();

        EnvioResponseDTO response =
                envioService.planificarEnvio(request);

        assertThat(response.getId()).isEqualTo(10L);
        assertThat(response.getEstado())
                .isEqualTo("EN_PREPARACION");

        verify(envioRepository).save(any(Envio.class));
    }

    @Test
    void planificarEnvio_DeberiaRechazarDuplicados() {

        EnvioRequestDTO request = new EnvioRequestDTO();
        request.setDonacionId(1L);

        when(envioRepository.existsByDonacionId(1L))
                .thenReturn(true);

        assertThatThrownBy(() ->
                envioService.planificarEnvio(request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");

        verify(envioRepository, never())
                .save(any(Envio.class));
    }

    @Test
    void procesarDonacionesAutomaticas_DeberiaUsarTransporteAereo() {

        DonacionDTO donacion = new DonacionDTO();
        donacion.setId(1L);
        donacion.setNombreObjeto("Caja de medicamentos");
        donacion.setMonto(10000.0);

        when(donacionClient.buscarPorPalabra("medicamento"))
                .thenReturn(List.of(donacion));

        simularGuardado();

        List<EnvioResponseDTO> resultados =
                envioService.procesarDonacionesAutomaticas(
                        "medicamento"
                );

        assertThat(resultados).hasSize(1);

        assertThat(resultados.get(0).getTipoTransporte())
                .isEqualTo("AEREO");

        assertThat(resultados.get(0).getCentroAcopioOrigen())
                .isEqualTo("Farmacia Central / Hospital");
    }

    @Test
    void procesarEventoRabbitMQ_DeberiaRegistrarEnvio() {

        DonacionEvent evento = new DonacionEvent(
                6L,
                "Donante de prueba",
                5000.0,
                "PENDIENTE"
        );

        simularGuardado();

        EnvioResponseDTO resultado =
                envioService.procesarEventoRabbitMQ(evento);

        assertThat(resultado.getId()).isEqualTo(10L);

        assertThat(resultado.getEstado())
                .isEqualTo("EN_PREPARACION");

        assertThat(resultado.getTipoTransporte())
                .isEqualTo("TERRESTRE");

        verify(envioRepository).save(any(Envio.class));
    }

    @Test
    void procesarEventoRabbitMQ_DeberiaReutilizarEnvioExistente() {

        DonacionEvent evento = new DonacionEvent(
                6L,
                "Donante de prueba",
                5000.0,
                "PENDIENTE"
        );

        Envio existente = crearEnvio(
                20L, 6L, "EN_PREPARACION"
        );

        when(envioRepository
                .findFirstByDonacionIdOrderByIdAsc(6L))
                .thenReturn(Optional.of(existente));

        EnvioResponseDTO resultado =
                envioService.procesarEventoRabbitMQ(evento);

        assertThat(resultado.getId()).isEqualTo(20L);

        verify(envioRepository, never())
                .save(any(Envio.class));
    }

    @Test
    void procesarEventoRabbitMQ_DeberiaRechazarMontoNegativo() {

        DonacionEvent evento = new DonacionEvent(
                999L,
                "Prueba invalida",
                -5000.0,
                "PENDIENTE"
        );

        assertThatThrownBy(() ->
                envioService.procesarEventoRabbitMQ(evento))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Evento de donacion invalido");

        verify(envioRepository, never())
                .save(any(Envio.class));
    }

    @Test
    void actualizarEstado_DeberiaNotificarADonaciones() {

        Envio envio = crearEnvio(
                1L, 99L, "EN_TRANSITO"
        );

        when(envioRepository.findById(1L))
                .thenReturn(Optional.of(envio));

        when(envioRepository.save(any(Envio.class)))
                .thenAnswer(invocation ->
                        invocation.getArgument(0));

        EnvioResponseDTO response =
                envioService.actualizarEstado(1L, "ENTREGADO");

        assertThat(response.getEstado())
                .isEqualTo("ENTREGADO");

        verify(donacionClient).completarDonacion(99L);
        verify(envioRepository).save(envio);
    }

    @Test
    void actualizarEstado_DeberiaFallarSiNoExiste() {

        when(envioRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() ->
                envioService.actualizarEstado(999L, "ENTREGADO"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("404");

        verify(donacionClient, never())
                .completarDonacion(anyLong());

        verify(envioRepository, never())
                .save(any(Envio.class));
    }

    @Test
    void actualizarEstado_NoDeberiaGuardarSiFallaFeign() {

        Envio envio = crearEnvio(
                1L, 99L, "EN_TRANSITO"
        );

        when(envioRepository.findById(1L))
                .thenReturn(Optional.of(envio));

        doThrow(new RuntimeException("Error de conexion"))
                .when(donacionClient)
                .completarDonacion(99L);

        assertThatThrownBy(() ->
                envioService.actualizarEstado(1L, "ENTREGADO"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("502");

        assertThat(envio.getEstado())
                .isEqualTo("EN_TRANSITO");

        verify(envioRepository, never())
                .save(any(Envio.class));
    }

    private void simularGuardado() {

        when(envioRepository.save(any(Envio.class)))
                .thenAnswer(invocation -> {

                    Envio envio = invocation.getArgument(0);
                    envio.setId(10L);

                    return envio;
                });
    }

    private Envio crearEnvio(
            Long id,
            Long donacionId,
            String estado
    ) {

        Envio envio = new Envio();

        envio.setId(id);
        envio.setDonacionId(donacionId);
        envio.setCentroAcopioOrigen("Bodega General");
        envio.setDestino("Punto de Acopio");
        envio.setTipoTransporte("TERRESTRE");
        envio.setEstado(estado);

        return envio;
    }
}
