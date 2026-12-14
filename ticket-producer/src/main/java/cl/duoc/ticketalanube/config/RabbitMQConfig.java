package cl.duoc.ticketalanube.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessagePostProcessor;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.beans.factory.annotation.Qualifier;

import com.fasterxml.jackson.databind.ObjectMapper;

@Configuration
public class RabbitMQConfig {

	public static final String MAIN_QUEUE = "ticket.queue";
	public static final String DLX_QUEUE = "ticket.dlq";
	public static final String MAIN_EXCHANGE = "ticket.exchange";
	public static final String DLX_EXCHANGE = "ticket.dlx.exchange";
	public static final String MAIN_ROUTING_KEY = "ticket.routing.key";
	public static final String DLX_ROUTING_KEY = "ticket.dlq.routing.key";

	@Bean
	Queue mainQueue() {
		Map<String, Object> arguments = new HashMap<>();
		arguments.put("x-dead-letter-exchange", DLX_EXCHANGE);
		arguments.put("x-dead-letter-routing-key", DLX_ROUTING_KEY);
		return QueueBuilder.durable(MAIN_QUEUE).withArguments(arguments).build();
	}

	@Bean
	Queue deadLetterQueue() {
		return QueueBuilder.durable(DLX_QUEUE).build();
	}

	@Bean
	DirectExchange mainExchange() {
		return new DirectExchange(MAIN_EXCHANGE, true, false);
	}

	@Bean
	DirectExchange deadLetterExchange() {
		return new DirectExchange(DLX_EXCHANGE, true, false);
	}

	@Bean
	Binding mainBinding(
			@Qualifier("mainQueue") Queue mainQueue,
			@Qualifier("mainExchange") DirectExchange mainExchange) {
		return BindingBuilder.bind(mainQueue).to(mainExchange).with(MAIN_ROUTING_KEY);
	}

	@Bean
	Binding deadLetterBinding(
			@Qualifier("deadLetterQueue") Queue deadLetterQueue,
			@Qualifier("deadLetterExchange") DirectExchange deadLetterExchange) {
		return BindingBuilder.bind(deadLetterQueue).to(deadLetterExchange).with(DLX_ROUTING_KEY);
	}

	@Bean
	MessageConverter jacksonMessageConverter(ObjectMapper objectMapper) {
		return new Jackson2JsonMessageConverter(objectMapper);
	}

	@Bean
	RabbitTemplate rabbitTemplate(ConnectionFactory connectionFactory, MessageConverter jacksonMessageConverter) {
		RabbitTemplate template = new RabbitTemplate(connectionFactory);
		template.setMessageConverter(jacksonMessageConverter);
		template.setBeforePublishPostProcessors(persistentMessageProcessor());
		return template;
	}

	private MessagePostProcessor persistentMessageProcessor() {
		return (Message message) -> {
			message.getMessageProperties().setDeliveryMode(MessageDeliveryMode.PERSISTENT);
			return message;
		};
	}
}
