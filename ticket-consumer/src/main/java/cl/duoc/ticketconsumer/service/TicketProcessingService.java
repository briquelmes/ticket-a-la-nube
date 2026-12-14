package cl.duoc.ticketconsumer.service;

import java.util.Locale;

import cl.duoc.ticketconsumer.dto.TicketQueueMessage;
import cl.duoc.ticketconsumer.entity.TicketEntity;
import cl.duoc.ticketconsumer.repository.TicketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TicketProcessingService {

    private static final Logger log = LoggerFactory.getLogger(TicketProcessingService.class);
    private static final String FORCED_ERROR =
            "Error forzado en el procesamiento del ticket para enviar a DLQ";

    private final TicketRepository ticketRepository;
    private final TicketPdfService ticketPdfService;
    private final AwsS3Service awsS3Service;

    public TicketProcessingService(
            TicketRepository ticketRepository,
            TicketPdfService ticketPdfService,
            AwsS3Service awsS3Service) {
        this.ticketRepository = ticketRepository;
        this.ticketPdfService = ticketPdfService;
        this.awsS3Service = awsS3Service;
    }

    @Transactional
    public void processTicketMessage(TicketQueueMessage msg) {
        if (msg == null || msg.simulateError() || containsError(msg.eventId()) || containsError(msg.userId())) {
            throw new RuntimeException(FORCED_ERROR);
        }
        if (ticketRepository.existsById(msg.ticketId())) {
            log.info("El ticket {} ya fue procesado; se omite el mensaje duplicado", msg.ticketId());
            return;
        }

        byte[] pdf = ticketPdfService.generate(msg);
        String objectKey = awsS3Service.uploadTicketPdf(msg.eventId(), msg.userId(), msg.ticketId(), pdf);
        TicketEntity ticket = new TicketEntity(
                msg.ticketId(),
                msg.eventId(),
                msg.userId(),
                msg.status(),
                msg.createdAt(),
                objectKey,
                msg.correlationId());
        ticketRepository.save(ticket);
    }

    private boolean containsError(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("error");
    }
}
