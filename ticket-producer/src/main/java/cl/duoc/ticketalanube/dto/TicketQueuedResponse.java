package cl.duoc.ticketalanube.dto;

import cl.duoc.ticketalanube.model.TicketStatus;

public record TicketQueuedResponse(
		String ticketId,
		String correlationId,
		String eventId,
		String userId,
		TicketStatus status,
		String objectKey,
		String queueStatus,
		String message) {
}
