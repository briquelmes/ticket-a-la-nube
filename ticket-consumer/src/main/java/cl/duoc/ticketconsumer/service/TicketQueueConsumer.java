package cl.duoc.ticketconsumer.service;

import java.io.IOException;

import com.fasterxml.jackson.databind.ObjectMapper;
import cl.duoc.ticketconsumer.config.RabbitMQConfig;
import cl.duoc.ticketconsumer.dto.TicketQueueMessage;
import com.rabbitmq.client.Channel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Service;

@Service
public class TicketQueueConsumer {

    private static final Logger log = LoggerFactory.getLogger(TicketQueueConsumer.class);

    private final ObjectMapper objectMapper;
    private final TicketProcessingService ticketProcessingService;

    public TicketQueueConsumer(ObjectMapper objectMapper, TicketProcessingService ticketProcessingService) {
        this.objectMapper = objectMapper;
        this.ticketProcessingService = ticketProcessingService;
    }

    @RabbitListener(
            id = RabbitMQConfig.TICKET_LISTENER_ID,
            queues = RabbitMQConfig.MAIN_QUEUE,
            ackMode = "MANUAL")
    public void recibirMensajeConAckManual(Message mensaje, Channel canal) throws IOException {
        long deliveryTag = mensaje.getMessageProperties().getDeliveryTag();
        try {
            TicketQueueMessage ticketMessage =
                    objectMapper.readValue(mensaje.getBody(), TicketQueueMessage.class);
            ticketProcessingService.processTicketMessage(ticketMessage);
            canal.basicAck(deliveryTag, false);
            log.info("Ticket procesado correctamente; deliveryTag={}", deliveryTag);
        } catch (Exception exception) {
            log.error("No se pudo procesar el mensaje; se enviará a la DLQ. deliveryTag={}", deliveryTag, exception);
            canal.basicNack(deliveryTag, false, false);
        }
    }
}
