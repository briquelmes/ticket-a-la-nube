package cl.duoc.ticketalanube.service;

import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.stereotype.Service;

import cl.duoc.ticketalanube.dto.BindingDTO;

@Service
public class AdminRabbitServiceImpl implements AdminRabbitService {

	private final AmqpAdmin amqpAdmin;

	public AdminRabbitServiceImpl(AmqpAdmin amqpAdmin) {
		this.amqpAdmin = amqpAdmin;
	}

	@Override
	public void crearCola(String nombreCola) {
		amqpAdmin.declareQueue(new Queue(nombreCola, true));
	}

	@Override
	public void crearExchange(String nombreExchange) {
		amqpAdmin.declareExchange(new DirectExchange(nombreExchange, true, false));
	}

	@Override
	public void crearBinding(BindingDTO binding) {
		amqpAdmin.declareBinding(new Binding(
				binding.nombreCola(),
				Binding.DestinationType.QUEUE,
				binding.nombreExchange(),
				binding.routingKey(),
				null));
	}

	@Override
	public void eliminarCola(String nombreCola) {
		amqpAdmin.deleteQueue(nombreCola);
	}

	@Override
	public void eliminarExchange(String nombreExchange) {
		amqpAdmin.deleteExchange(nombreExchange);
	}
}
