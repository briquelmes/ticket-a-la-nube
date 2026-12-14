package cl.duoc.ticketalanube.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import cl.duoc.ticketalanube.dto.CreateTicketRequest;
import cl.duoc.ticketalanube.dto.EventStatisticsResponse;
import cl.duoc.ticketalanube.dto.TicketQueueMessage;
import cl.duoc.ticketalanube.dto.TicketQueuedResponse;
import cl.duoc.ticketalanube.dto.TicketResponse;
import cl.duoc.ticketalanube.dto.UpdateTicketRequest;
import cl.duoc.ticketalanube.entity.TicketEntity;
import cl.duoc.ticketalanube.exception.InvalidTicketException;
import cl.duoc.ticketalanube.exception.StorageException;
import cl.duoc.ticketalanube.exception.TicketNotFoundException;
import cl.duoc.ticketalanube.model.TicketStatus;
import cl.duoc.ticketalanube.repository.TicketRepository;

@Service
public class TicketService {

	private static final Pattern SAFE_IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]{1,60}");

	private final AwsS3Service s3Service;
	private final TicketPdfService pdfService;
	private final TicketRepository ticketRepository;
	private final TicketProducerService ticketProducerService;

	@Value("${ticket.storage.bucket}")
	private String bucket;

	public TicketService(
			AwsS3Service s3Service,
			TicketPdfService pdfService,
			TicketRepository ticketRepository,
			TicketProducerService ticketProducerService) {
		this.s3Service = s3Service;
		this.pdfService = pdfService;
		this.ticketRepository = ticketRepository;
		this.ticketProducerService = ticketProducerService;
	}

	public TicketQueuedResponse create(CreateTicketRequest request) {
		if (request == null) {
			throw new InvalidTicketException("Los datos del ticket son obligatorios");
		}
		validateIdentifier(request.eventId(), "eventId");
		validateIdentifier(request.userId(), "userId");
		TicketStatus status = request.status() == null ? TicketStatus.RESERVADO : request.status();
		String ticketId = UUID.randomUUID().toString();
		String correlationId = UUID.randomUUID().toString();
		String objectKey = ticketKey(request.eventId(), request.userId(), ticketId);
		TicketQueueMessage message = new TicketQueueMessage(
				ticketId,
				correlationId,
				request.eventId(),
				request.userId(),
				status,
				Instant.now(),
				objectKey,
				Boolean.TRUE.equals(request.simulateError()));

		ticketProducerService.publish(message);
		return new TicketQueuedResponse(
				ticketId,
				correlationId,
				request.eventId(),
				request.userId(),
				status,
				objectKey,
				"ENQUEUED",
				"Ticket encolado para procesamiento");
	}

	@Transactional(readOnly = true)
	public List<TicketResponse> history(String eventId, String userId, TicketStatus status) {
		String normalizedEventId = normalizeFilter(eventId, "eventId");
		String normalizedUserId = normalizeFilter(userId, "userId");
		return ticketRepository.searchTickets(normalizedEventId, normalizedUserId, status).stream()
				.map(this::toResponse)
				.toList();
	}

	@Transactional(readOnly = true)
	public TicketResponse upload(String ticketId) {
		TicketEntity ticket = findTicket(ticketId);
		TicketResponse response = toResponse(ticket);
		s3Service.upload(requireBucket(), ticket.getObjectKey(), pdfService.generate(response), "application/pdf");
		return response;
	}

	@Transactional(readOnly = true)
	public byte[] download(String ticketId) {
		return s3Service.download(requireBucket(), findTicket(ticketId).getObjectKey());
	}

	@Transactional(readOnly = true)
	public byte[] downloadByEventOrUser(String eventId, String userId) {
		boolean hasEventId = eventId != null && !eventId.isBlank();
		boolean hasUserId = userId != null && !userId.isBlank();
		if (hasEventId == hasUserId) {
			throw new InvalidTicketException("Indica exactamente uno de estos filtros: eventId o userId");
		}

		List<TicketResponse> tickets = history(hasEventId ? eventId : null, hasUserId ? userId : null, null);
		if (tickets.isEmpty()) {
			throw new TicketNotFoundException(hasEventId ? "eventId=" + eventId : "userId=" + userId);
		}

		try (ByteArrayOutputStream output = new ByteArrayOutputStream();
				ZipOutputStream zip = new ZipOutputStream(output)) {
			for (TicketResponse ticket : tickets) {
				zip.putNextEntry(new ZipEntry(ticket.id() + ".pdf"));
				zip.write(s3Service.download(requireBucket(), ticket.objectKey()));
				zip.closeEntry();
			}
			return output.toByteArray();
		} catch (IOException exception) {
			throw new StorageException("No se pudo preparar el archivo ZIP de tickets", 500, exception);
		}
	}

	@Transactional
	public TicketResponse update(String ticketId, UpdateTicketRequest request) {
		TicketEntity current = findTicket(ticketId);
		if (request == null) {
			throw new InvalidTicketException("Los datos para actualizar el ticket son obligatorios");
		}
		validateIdentifier(request.eventId(), "eventId");
		validateIdentifier(request.userId(), "userId");
		if (request.status() == null) {
			throw new InvalidTicketException("El estado del ticket es obligatorio");
		}

		String oldObjectKey = current.getObjectKey();
		String newObjectKey = ticketKey(request.eventId(), request.userId(), current.getId());
		TicketResponse updated = new TicketResponse(
				current.getId(),
				request.eventId(),
				request.userId(),
				request.status(),
				current.getCreatedAt(),
				newObjectKey);
		s3Service.upload(requireBucket(), newObjectKey, pdfService.generate(updated), "application/pdf");
		current.updateDetails(request.eventId(), request.userId(), request.status(), newObjectKey);
		TicketEntity saved = ticketRepository.save(current);

		if (!oldObjectKey.equals(newObjectKey)) {
			s3Service.delete(requireBucket(), oldObjectKey);
		}
		return toResponse(saved);
	}

	@Transactional
	public void delete(String ticketId) {
		TicketEntity ticket = findTicket(ticketId);
		s3Service.delete(requireBucket(), ticket.getObjectKey());
		ticketRepository.delete(ticket);
	}

	@Transactional(readOnly = true)
	public EventStatisticsResponse statistics(String eventId) {
		validateIdentifier(eventId, "eventId");
		return new EventStatisticsResponse(
				eventId,
				ticketRepository.countByEventId(eventId),
				ticketRepository.countByEventIdAndStatus(eventId, TicketStatus.RESERVADO),
				ticketRepository.countByEventIdAndStatus(eventId, TicketStatus.VENDIDO),
				ticketRepository.countByEventIdAndStatus(eventId, TicketStatus.CANCELADO));
	}

	private TicketEntity findTicket(String ticketId) {
		validateIdentifier(ticketId, "ticketId");
		return ticketRepository.findById(ticketId).orElseThrow(() -> new TicketNotFoundException(ticketId));
	}

	private TicketResponse toResponse(TicketEntity ticket) {
		return new TicketResponse(
				ticket.getId(),
				ticket.getEventId(),
				ticket.getUserId(),
				ticket.getStatus(),
				ticket.getCreatedAt(),
				ticket.getObjectKey());
	}

	private String requireBucket() {
		if (bucket == null || bucket.isBlank()) {
			throw new IllegalStateException("Configura el nombre del bucket en la variable S3_BUCKET");
		}
		return bucket;
	}

	private String ticketKey(String eventId, String userId, String ticketId) {
		return "events/" + eventId + "/users/" + userId + "/" + ticketId + ".pdf";
	}

	private String normalizeFilter(String value, String field) {
		if (value == null || value.isBlank()) {
			return null;
		}
		validateIdentifier(value, field);
		return value;
	}

	private void validateIdentifier(String value, String field) {
		if (value == null || !SAFE_IDENTIFIER.matcher(value).matches()) {
			throw new InvalidTicketException(
					field + " debe tener entre 1 y 60 caracteres alfanumericos, guion o guion bajo");
		}
	}
}
