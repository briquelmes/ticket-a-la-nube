package cl.duoc.ticketconsumer.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;

import cl.duoc.ticketconsumer.dto.TicketQueueMessage;
import cl.duoc.ticketconsumer.entity.TicketEntity;
import cl.duoc.ticketconsumer.model.TicketStatus;
import cl.duoc.ticketconsumer.repository.TicketRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TicketProcessingServiceTest {

    @Mock
    private TicketRepository ticketRepository;
    @Mock
    private TicketPdfService ticketPdfService;
    @Mock
    private AwsS3Service awsS3Service;

    private TicketProcessingService processingService;
    private TicketQueueMessage message;

    @BeforeEach
    void setUp() {
        processingService = new TicketProcessingService(ticketRepository, ticketPdfService, awsS3Service);
        message = new TicketQueueMessage(
                "ticket-123",
                "correlation-123",
                "event-123",
                "user-123",
                TicketStatus.RESERVADO,
                Instant.parse("2026-01-01T10:00:00Z"),
                "ignored/from-producer.pdf",
                false);
    }

    @Test
    void processesPdfUploadsToS3AndPersistsTicket() {
        when(ticketRepository.existsById("ticket-123")).thenReturn(false);
        when(ticketPdfService.generate(message)).thenReturn(new byte[] {1, 2, 3});
        when(awsS3Service.uploadTicketPdf("event-123", "user-123", "ticket-123", new byte[] {1, 2, 3}))
                .thenReturn("events/event-123/users/user-123/ticket-123.pdf");

        processingService.processTicketMessage(message);

        ArgumentCaptor<TicketEntity> ticketCaptor = ArgumentCaptor.forClass(TicketEntity.class);
        verify(ticketRepository).save(ticketCaptor.capture());
        assertEquals("ticket-123", ticketCaptor.getValue().getId());
        assertEquals("events/event-123/users/user-123/ticket-123.pdf", ticketCaptor.getValue().getObjectKey());
        verify(ticketPdfService).generate(message);
        verify(awsS3Service).uploadTicketPdf("event-123", "user-123", "ticket-123", new byte[] {1, 2, 3});
    }

    @Test
    void skipsPdfAndSaveForDuplicateTicket() {
        when(ticketRepository.existsById("ticket-123")).thenReturn(true);

        processingService.processTicketMessage(message);

        verify(ticketPdfService, never()).generate(any());
        verify(awsS3Service, never()).uploadTicketPdf(any(), any(), any(), any());
        verify(ticketRepository, never()).save(any());
    }

    @Test
    void forcedErrorIsPropagated() {
        TicketQueueMessage forcedError = new TicketQueueMessage(
                message.ticketId(),
                message.correlationId(),
                message.eventId(),
                message.userId(),
                message.status(),
                message.createdAt(),
                message.objectKey(),
                true);

        RuntimeException exception = assertThrows(
                RuntimeException.class,
                () -> processingService.processTicketMessage(forcedError));

        assertEquals("Error forzado en el procesamiento del ticket para enviar a DLQ", exception.getMessage());
        verify(ticketRepository, never()).existsById(eq("ticket-123"));
    }

    @Test
    void eventOrUserContainingErrorIsRejectedCaseInsensitively() {
        TicketQueueMessage invalidMessage = new TicketQueueMessage(
                message.ticketId(),
                message.correlationId(),
                "EVENT-ERROR-123",
                message.userId(),
                message.status(),
                message.createdAt(),
                message.objectKey(),
                false);

        assertThrows(RuntimeException.class, () -> processingService.processTicketMessage(invalidMessage));

        verify(ticketRepository, never()).existsById("ticket-123");
    }
}
