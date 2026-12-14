package cl.duoc.ticketconsumer.service;

import org.springframework.amqp.rabbit.listener.MessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.stereotype.Service;

@Service
public class RabbitListenerControlService {

    private final RabbitListenerEndpointRegistry registry;

    public RabbitListenerControlService(RabbitListenerEndpointRegistry registry) {
        this.registry = registry;
    }

    public void pause(String id) {
        container(id).stop();
    }

    public void resume(String id) {
        container(id).start();
    }

    public String status(String id) {
        return container(id).isRunning() ? "activo" : "pausado";
    }

    private MessageListenerContainer container(String id) {
        MessageListenerContainer container = registry.getListenerContainer(id);
        if (container == null) {
            throw new IllegalArgumentException("No existe un listener registrado con id: " + id);
        }
        return container;
    }
}
