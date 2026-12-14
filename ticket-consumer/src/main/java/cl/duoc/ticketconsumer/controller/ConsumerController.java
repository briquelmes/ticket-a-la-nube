package cl.duoc.ticketconsumer.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeoutException;

import com.fasterxml.jackson.databind.ObjectMapper;
import cl.duoc.ticketconsumer.config.RabbitMQConfig;
import cl.duoc.ticketconsumer.dto.ConsumerProcessSummary;
import cl.duoc.ticketconsumer.dto.TicketQueueMessage;
import cl.duoc.ticketconsumer.entity.TicketEntity;
import cl.duoc.ticketconsumer.repository.TicketRepository;
import cl.duoc.ticketconsumer.service.TicketProcessingService;
import com.rabbitmq.client.GetResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.connection.Connection;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/consumer")
public class ConsumerController {

    private static final Logger log = LoggerFactory.getLogger(ConsumerController.class);

    private final ConnectionFactory connectionFactory;
    private final ObjectMapper objectMapper;
    private final TicketProcessingService ticketProcessingService;
    private final TicketRepository ticketRepository;

    public ConsumerController(
            ConnectionFactory connectionFactory,
            ObjectMapper objectMapper,
            TicketProcessingService ticketProcessingService,
            TicketRepository ticketRepository) {
        this.connectionFactory = connectionFactory;
        this.objectMapper = objectMapper;
        this.ticketProcessingService = ticketProcessingService;
        this.ticketRepository = ticketRepository;
    }

    @PostMapping("/process-queue")
    public ConsumerProcessSummary processQueue() throws IOException, TimeoutException {
        List<String> processedTicketIds = new ArrayList<>();
        List<String> failedMessages = new ArrayList<>();
        int failedToDlqCount = 0;

        try (Connection connection = connectionFactory.createConnection();
                com.rabbitmq.client.Channel channel = connection.createChannel(false)) {
            GetResponse response;
            while ((response = channel.basicGet(RabbitMQConfig.MAIN_QUEUE, false)) != null) {
                long deliveryTag = response.getEnvelope().getDeliveryTag();
                try {
                    TicketQueueMessage ticketMessage =
                            objectMapper.readValue(response.getBody(), TicketQueueMessage.class);
                    ticketProcessingService.processTicketMessage(ticketMessage);
                    channel.basicAck(deliveryTag, false);
                    processedTicketIds.add(ticketMessage.ticketId());
                } catch (Exception exception) {
                    channel.basicNack(deliveryTag, false, false);
                    failedToDlqCount++;
                    String failure = "deliveryTag=" + deliveryTag + ": " + exception.getMessage();
                    failedMessages.add(failure);
                    log.error("No se pudo procesar el mensaje manual; se envió a la DLQ. {}", failure, exception);
                }
            }
        }

        return new ConsumerProcessSummary(
                processedTicketIds.size(),
                failedToDlqCount,
                List.copyOf(processedTicketIds),
                List.copyOf(failedMessages));
    }

    @GetMapping("/tickets")
    public List<TicketEntity> listTickets() {
        return ticketRepository.findAll();
    }
}
