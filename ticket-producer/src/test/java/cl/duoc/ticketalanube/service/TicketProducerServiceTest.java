package cl.duoc.ticketalanube.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import cl.duoc.ticketalanube.config.RabbitMQConfig;
import cl.duoc.ticketalanube.dto.TicketQueueMessage;
import cl.duoc.ticketalanube.exception.TicketQueueException;
import cl.duoc.ticketalanube.model.TicketStatus;

class TicketProducerServiceTest {

	private final RabbitTemplate rabbitTemplate = org.mockito.Mockito.mock(RabbitTemplate.class);
	private final TicketProducerService producerService = new TicketProducerService(rabbitTemplate);

	@Test
	void publishesPersistentMessageWithCorrelationId() {
		TicketQueueMessage message = new TicketQueueMessage(
				"ticket1",
				"correlation1",
				"event1",
				"user1",
				TicketStatus.RESERVADO,
				Instant.parse("2026-11-09T12:00:00Z"),
				"events/event1/users/user1/ticket1.pdf",
				false);

		producerService.publish(message);

		ArgumentCaptor<MessagePostProcessor> processor = ArgumentCaptor.forClass(MessagePostProcessor.class);
		verify(rabbitTemplate).convertAndSend(
				eq(RabbitMQConfig.MAIN_EXCHANGE),
				eq(RabbitMQConfig.MAIN_ROUTING_KEY),
				eq(message),
				processor.capture());
		Message processed = processor.getValue().postProcessMessage(new Message(new byte[0], new MessageProperties()));
		assertEquals(MessageDeliveryMode.PERSISTENT, processed.getMessageProperties().getDeliveryMode());
		assertEquals("correlation1", processed.getMessageProperties().getCorrelationId());
		assertEquals("correlation1", processed.getMessageProperties().getHeader("correlationId"));
	}

	@Test
	void wrapsRabbitPublicationFailures() {
		doThrow(new AmqpException("broker unavailable"))
				.when(rabbitTemplate)
				.convertAndSend(
						eq(RabbitMQConfig.MAIN_EXCHANGE),
						eq(RabbitMQConfig.MAIN_ROUTING_KEY),
						any(TicketQueueMessage.class),
						any(MessagePostProcessor.class));
		TicketQueueMessage message = new TicketQueueMessage(
				"ticket1", "correlation1", "event1", "user1", TicketStatus.RESERVADO,
				Instant.now(), "object-key", false);

		assertThrows(TicketQueueException.class, () -> producerService.publish(message));
	}
}
