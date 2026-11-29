
package com.gestionDonaton.gestion_logistica.consumer;

import com.gestionDonaton.gestion_logistica.dto.DonacionEvent;
import com.gestionDonaton.gestion_logistica.service.EnvioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class LogisticaConsumer {

    private static final Logger log =
            LoggerFactory.getLogger(LogisticaConsumer.class);

    private final EnvioService envioService;

    public LogisticaConsumer(EnvioService envioService) {
        this.envioService = envioService;
    }

    @RabbitListener(queues = "${app.rabbitmq.queues.logistica}")
    public void procesarOrdenLogistica(DonacionEvent evento) {

        Long donacionId = evento != null
                ? evento.idDonacion()
                : null;

        log.info(
                "Evento RabbitMQ recibido: donacion={}",
                donacionId
        );

        try {

            envioService.procesarEventoRabbitMQ(evento);

            log.info(
                    "Orden logistica procesada correctamente: donacion={}",
                    donacionId
            );

        } catch (RuntimeException e) {

            log.error(
                    "Error procesando evento RabbitMQ: donacion={}",
                    donacionId,
                    e
            );

            throw e;
        }
    }
}
