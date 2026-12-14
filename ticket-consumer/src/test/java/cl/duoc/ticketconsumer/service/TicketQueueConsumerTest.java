package cl.duoc.ticketconsumer.service;

import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import java.nio.charset.StandardCharsets;

import com.fasterxml.jackson.databind.ObjectMapper;
import cl.duoc.ticketconsumer.dto.TicketQueueMessage;
import com.rabbitmq.client.Channel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;

@ExtendWith(MockitoExtension.class)
class TicketQueueConsumerTest {

    @Mock
    private TicketProcessingService processingService;
    @Mock
    private Channel channel;

    private TicketQueueConsumer consumer;
    private Message message;

    @BeforeEach
    void setUp() throws Exception {
        consumer = new TicketQueueConsumer(new ObjectMapper().findAndRegisterModules(), processingService);
        TicketQueueMessage ticketMessage =
                new TicketQueueMessage("ticket-1", "corr-1", "event-1", "user-1", null, null, null, false);
        MessageProperties properties = new MessageProperties();
        properties.setDeliveryTag(17L);
        message = new Message(new ObjectMapper().writeValueAsBytes(ticketMessage), properties);
    }

    @Test
    void acknowledgesOnSuccess() throws Exception {
        consumer.recibirMensajeConAckManual(message, channel);

        verify(processingService).processTicketMessage(org.mockito.ArgumentMatchers.any(TicketQueueMessage.class));
        verify(channel).basicAck(17L, false);
    }

    @Test
    void rejectsWithoutRequeueOnProcessingError() throws Exception {
        doThrow(new IllegalStateException("failed"))
                .when(processingService)
                .processTicketMessage(org.mockito.ArgumentMatchers.any(TicketQueueMessage.class));

        consumer.recibirMensajeConAckManual(message, channel);

        verify(channel).basicNack(17L, false, false);
    }

    @Test
    void rejectsMalformedJsonWithoutInvokingProcessor() throws Exception {
        Message malformed = new Message("not-json".getBytes(StandardCharsets.UTF_8), message.getMessageProperties());

        consumer.recibirMensajeConAckManual(malformed, channel);

        verifyNoInteractions(processingService);
        verify(channel).basicNack(17L, false, false);
    }
}
