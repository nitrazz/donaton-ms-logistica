
package com.gestionDonaton.gestion_logistica.service;

import com.gestionDonaton.gestion_logistica.client.DonacionClient;
import com.gestionDonaton.gestion_logistica.dto.DonacionDTO;
import com.gestionDonaton.gestion_logistica.dto.DonacionEvent;
import com.gestionDonaton.gestion_logistica.dto.EnvioRequestDTO;
import com.gestionDonaton.gestion_logistica.dto.EnvioResponseDTO;
import com.gestionDonaton.gestion_logistica.entity.Envio;
import com.gestionDonaton.gestion_logistica.factory.EnvioFactory;
import com.gestionDonaton.gestion_logistica.repository.EnvioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

@Service
public class EnvioService {

    private static final Logger log =
            LoggerFactory.getLogger(EnvioService.class);

    private final EnvioRepository envioRepository;
    private final EnvioFactory envioFactory;
    private final DonacionClient donacionClient;

    public EnvioService(
            EnvioRepository envioRepository,
            EnvioFactory envioFactory,
            DonacionClient donacionClient
    ) {
        this.envioRepository = envioRepository;
        this.envioFactory = envioFactory;
        this.donacionClient = donacionClient;
    }

    public EnvioResponseDTO planificarEnvio(EnvioRequestDTO request) {

        if (request == null || request.getDonacionId() == null
                || request.getDonacionId() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "ID de donacion invalido"
            );
        }

        if (envioRepository.existsByDonacionId(request.getDonacionId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "La donacion ya tiene un envio registrado"
            );
        }

        Envio nuevoEnvio = envioFactory.crearEnvio(request);

        return mapToResponseDTO(envioRepository.save(nuevoEnvio));
    }

    public EnvioResponseDTO procesarEventoRabbitMQ(DonacionEvent evento) {

        if (evento == null
                || evento.idDonacion() == null
                || evento.idDonacion() <= 0
                || evento.donante() == null
                || evento.donante().isBlank()
                || evento.monto() == null
                || !Double.isFinite(evento.monto())
                || evento.monto() < 0
                || evento.estado() == null
                || evento.estado().isBlank()) {

            log.warn("Evento RabbitMQ invalido");

            throw new IllegalArgumentException(
                    "Evento de donacion invalido"
            );
        }

        DonacionDTO donacion = new DonacionDTO();

        donacion.setId(evento.idDonacion());
        donacion.setMonto(evento.monto());

        return registrarEnvioAutomatico(donacion);
    }

    private EnvioResponseDTO registrarEnvioAutomatico(
            DonacionDTO donacion
    ) {

        return envioRepository
                .findFirstByDonacionIdOrderByIdAsc(donacion.getId())
                .map(existente -> {

                    log.info(
                            "Envio existente reutilizado: donacion={}, envio={}",
                            donacion.getId(),
                            existente.getId()
                    );

                    return mapToResponseDTO(existente);

                })
                .orElseGet(() -> {

                    EnvioRequestDTO request =
                            autoDeterminarLogistica(donacion);

                    Envio envio = envioFactory.crearEnvio(request);
                    Envio guardado = envioRepository.save(envio);

                    log.info(
                            "Envio registrado correctamente: donacion={}, envio={}",
                            donacion.getId(),
                            guardado.getId()
                    );

                    return mapToResponseDTO(guardado);
                });
    }

    public List<EnvioResponseDTO> listarEnvios() {

        return envioRepository.findAll().stream()
                .map(this::mapToResponseDTO)
                .collect(Collectors.toList());
    }

    public List<EnvioResponseDTO> procesarDonacionesAutomaticas(
            String palabraClave
    ) {

        return donacionClient.buscarPorPalabra(palabraClave).stream()
                .map(this::registrarEnvioAutomatico)
                .collect(Collectors.toList());
    }

    public EnvioResponseDTO actualizarEstado(
            Long id,
            String nuevoEstado
    ) {

        Envio envio = envioRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Envío no encontrado"
                ));

        if (nuevoEstado == null || nuevoEstado.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Estado invalido"
            );
        }

        String estado = nuevoEstado.trim()
                .toUpperCase(Locale.ROOT);

        if ("ENTREGADO".equals(estado)) {

            try {
                donacionClient.completarDonacion(
                        envio.getDonacionId()
                );

                log.info(
                        "Donacion sincronizada correctamente: {}",
                        envio.getDonacionId()
                );

            } catch (Exception e) {

                log.error(
                        "Error sincronizando donacion {}",
                        envio.getDonacionId(),
                        e
                );

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "No se pudo sincronizar con Donaciones",
                        e
                );
            }
        }

        envio.setEstado(estado);

        return mapToResponseDTO(envioRepository.save(envio));
    }

    private EnvioRequestDTO autoDeterminarLogistica(
            DonacionDTO donacion
    ) {

        String objeto = donacion.getNombreObjeto() != null
                ? donacion.getNombreObjeto().toLowerCase(Locale.ROOT)
                : "";

        String centroAcopio;
        String destino;
        String tipoTransporte;

        if (objeto.contains("medicamento")
                || objeto.contains("remedio")
                || objeto.contains("vacuna")) {

            centroAcopio = "Farmacia Central / Hospital";
            destino = "Zona de Catástrofe - Centro Médico";
            tipoTransporte = "AEREO";

        } else if (objeto.contains("ropa")
                || objeto.contains("abrigo")
                || objeto.contains("calzado")) {

            centroAcopio = "Bodega Textil";
            destino = "Gimnasio Municipal (Albergue)";
            tipoTransporte = "TERRESTRE";

        } else {

            centroAcopio = "Bodega General";
            destino = "Punto de Acopio Estándar";
            tipoTransporte = "TERRESTRE";
        }

        EnvioRequestDTO request = new EnvioRequestDTO();

        request.setDonacionId(donacion.getId());
        request.setCentroAcopioOrigen(centroAcopio);
        request.setDestino(destino);
        request.setTipoTransporte(tipoTransporte);

        return request;
    }

    private EnvioResponseDTO mapToResponseDTO(Envio envio) {

        return new EnvioResponseDTO(
                envio.getId(),
                envio.getCentroAcopioOrigen(),
                envio.getDonacionId(),
                envio.getDestino(),
                envio.getTipoTransporte(),
                envio.getEstado(),
                envio.getFechaCreacion()
        );
    }
}
