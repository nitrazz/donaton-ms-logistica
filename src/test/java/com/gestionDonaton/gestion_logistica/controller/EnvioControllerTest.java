
package com.gestionDonaton.gestion_logistica.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gestionDonaton.gestion_logistica.client.DonacionClient;
import com.gestionDonaton.gestion_logistica.dto.DonacionDTO;
import com.gestionDonaton.gestion_logistica.dto.EnvioRequestDTO;
import com.gestionDonaton.gestion_logistica.dto.EnvioResponseDTO;
import com.gestionDonaton.gestion_logistica.service.EnvioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@ExtendWith(MockitoExtension.class)
class EnvioControllerTest {

    private MockMvc mockMvc;

    private ObjectMapper objectMapper;

    @Mock
    private EnvioService envioService;

    @Mock
    private DonacionClient donacionClient;

    private EnvioResponseDTO mockResponse;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders.standaloneSetup(
                new EnvioController(envioService, donacionClient)
        ).build();

        objectMapper = new ObjectMapper();

        mockResponse = new EnvioResponseDTO(
                1L,
                "Bodega General",
                1L,
                "Punto de Acopio",
                "TERRESTRE",
                "EN_PREPARACION",
                LocalDateTime.now()
        );
    }

    @Test
    void planificarEnvio_DeberiaRetornar201Created()
            throws Exception {

        EnvioRequestDTO request = new EnvioRequestDTO();

        request.setDonacionId(1L);
        request.setCentroAcopioOrigen("Bodega General");
        request.setDestino("Punto de Acopio");
        request.setTipoTransporte("TERRESTRE");

        when(envioService.planificarEnvio(
                any(EnvioRequestDTO.class)))
                .thenReturn(mockResponse);

        mockMvc.perform(post("/api/v1/envios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.estado")
                        .value("EN_PREPARACION"));
    }

    @Test
    void actualizarEstado_DeberiaRetornar200Ok()
            throws Exception {

        EnvioResponseDTO actualizado = new EnvioResponseDTO(
                1L,
                "Bodega General",
                1L,
                "Punto de Acopio",
                "TERRESTRE",
                "EN_CAMINO",
                LocalDateTime.now()
        );

        when(envioService.actualizarEstado(
                eq(1L), eq("EN_CAMINO")))
                .thenReturn(actualizado);

        mockMvc.perform(patch(
                        "/api/v1/envios/{id}/estado", 1L)
                        .param("nuevoEstado", "EN_CAMINO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estado")
                        .value("EN_CAMINO"));
    }

    @Test
    void procesarAutomatico_DeberiaRetornarListaDeEnvios()
            throws Exception {

        when(envioService.procesarDonacionesAutomaticas(
                "alimentos"))
                .thenReturn(List.of(mockResponse));

        mockMvc.perform(post(
                        "/api/v1/envios/procesar/{palabra}",
                        "alimentos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void listarEnvios_DeberiaRetornarTodosLosEnvios()
            throws Exception {

        when(envioService.listarEnvios())
                .thenReturn(List.of(mockResponse, mockResponse));

        mockMvc.perform(get("/api/v1/envios"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void probarConexion_DeberiaRetornarRespuestaDeDonacionClient()
            throws Exception {

        DonacionDTO donacion = new DonacionDTO();

        donacion.setId(1L);
        donacion.setNombreObjeto("Alimentos");
        donacion.setMonto(5000.0);

        when(donacionClient.buscarPorPalabra("test"))
                .thenReturn(List.of(donacion));

        mockMvc.perform(get(
                        "/api/v1/envios/test-conexion/{palabra}",
                        "test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].nombreObjeto")
                        .value("Alimentos"));
    }

    @Test
    void probarConexion_DeberiaRetornar500CuandoFallaElCliente()
            throws Exception {

        String mensajeError = "Connection timeout";

        when(donacionClient.buscarPorPalabra("test"))
                .thenThrow(new RuntimeException(mensajeError));

        mockMvc.perform(get(
                        "/api/v1/envios/test-conexion/{palabra}",
                        "test"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(
                        "Error conectando a Donaciones: "
                                + mensajeError));
    }
}
