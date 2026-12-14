package cl.duoc.ticketalanube.dto;

import java.time.Instant;

import cl.duoc.ticketalanube.model.TicketStatus;

public record TicketQueueMessage(
		String ticketId,
		String correlationId,
		String eventId,
		String userId,
		TicketStatus status,
		Instant createdAt,
		String objectKey,
		boolean simulateError) {
}
