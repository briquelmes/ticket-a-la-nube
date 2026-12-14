package cl.duoc.ticketalanube.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import cl.duoc.ticketalanube.config.RabbitMQConfig;
import cl.duoc.ticketalanube.dto.TicketQueueMessage;
import cl.duoc.ticketalanube.exception.TicketQueueException;

@Service
public class TicketProducerService {

	private static final Logger log = LoggerFactory.getLogger(TicketProducerService.class);

	private final RabbitTemplate rabbitTemplate;

	public TicketProducerService(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	public void publish(TicketQueueMessage message) {
		try {
			rabbitTemplate.convertAndSend(
					RabbitMQConfig.MAIN_EXCHANGE,
					RabbitMQConfig.MAIN_ROUTING_KEY,
					message,
					rabbitMessage -> {
						rabbitMessage.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
						rabbitMessage.getMessageProperties().setCorrelationId(message.correlationId());
						rabbitMessage.getMessageProperties().setHeader("correlationId", message.correlationId());
						return rabbitMessage;
					});
		} catch (RuntimeException exception) {
			log.error("No se pudo publicar el ticket {} en RabbitMQ", message.ticketId(), exception);
			throw new TicketQueueException("No se pudo encolar el ticket", exception);
		}
	}
}
