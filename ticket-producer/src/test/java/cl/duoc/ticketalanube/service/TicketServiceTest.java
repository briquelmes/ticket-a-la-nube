package cl.duoc.ticketalanube.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import cl.duoc.ticketalanube.dto.CreateTicketRequest;
import cl.duoc.ticketalanube.dto.TicketQueueMessage;
import cl.duoc.ticketalanube.dto.TicketQueuedResponse;
import cl.duoc.ticketalanube.dto.TicketResponse;
import cl.duoc.ticketalanube.dto.UpdateTicketRequest;
import cl.duoc.ticketalanube.entity.TicketEntity;
import cl.duoc.ticketalanube.exception.InvalidTicketException;
import cl.duoc.ticketalanube.model.TicketStatus;
import cl.duoc.ticketalanube.repository.TicketRepository;

class TicketServiceTest {

	private AwsS3Service s3Service;
	private TicketRepository ticketRepository;
	private TicketProducerService producerService;
	private TicketService ticketService;

	@BeforeEach
	void setUp() {
		s3Service = org.mockito.Mockito.mock(AwsS3Service.class);
		ticketRepository = org.mockito.Mockito.mock(TicketRepository.class);
		producerService = org.mockito.Mockito.mock(TicketProducerService.class);
		ticketService = new TicketService(s3Service, new TicketPdfService(), ticketRepository, producerService);
		ReflectionTestUtils.setField(ticketService, "bucket", "test-bucket");
	}

	@Test
	void enqueuesTicketWithoutPersistingOrUploadingSynchronously() {
		TicketQueuedResponse response = ticketService.create(
				new CreateTicketRequest("evento1", "usuario1", null, true));

		assertNotNull(response.ticketId());
		assertNotNull(response.correlationId());
		assertEquals(TicketStatus.RESERVADO, response.status());
		assertEquals("ENQUEUED", response.queueStatus());
		assertEquals("events/evento1/users/usuario1/" + response.ticketId() + ".pdf", response.objectKey());

		ArgumentCaptor<TicketQueueMessage> messageCaptor = ArgumentCaptor.forClass(TicketQueueMessage.class);
		verify(producerService).publish(messageCaptor.capture());
		assertEquals(response.ticketId(), messageCaptor.getValue().ticketId());
		assertEquals(response.correlationId(), messageCaptor.getValue().correlationId());
		assertEquals(true, messageCaptor.getValue().simulateError());
		assertNotNull(messageCaptor.getValue().createdAt());
		verify(ticketRepository, never()).save(any());
		verify(s3Service, never()).upload(any(), any(), any(), any());
	}

	@Test
	void rejectsInvalidIdentifiersBeforePublishing() {
		assertThrows(InvalidTicketException.class,
				() -> ticketService.create(new CreateTicketRequest("evento/invalido", "usuario1", null, null)));

		verify(producerService, never()).publish(any());
	}

	@Test
	void historyReadsMatchingTicketsFromDatabase() {
		TicketEntity entity = ticket("ticket1", TicketStatus.VENDIDO);
		when(ticketRepository.searchTickets("evento1", null, TicketStatus.VENDIDO)).thenReturn(List.of(entity));

		List<TicketResponse> history = ticketService.history("evento1", " ", TicketStatus.VENDIDO);

		assertEquals(1, history.size());
		assertEquals("ticket1", history.get(0).id());
		assertEquals(TicketStatus.VENDIDO, history.get(0).status());
	}

	@Test
	void uploadsRegeneratedPdfForTicketReadFromDatabase() {
		TicketEntity entity = ticket("ticket1", TicketStatus.RESERVADO);
		when(ticketRepository.findById("ticket1")).thenReturn(Optional.of(entity));

		TicketResponse response = ticketService.upload("ticket1");

		assertEquals("ticket1", response.id());
		verify(s3Service).upload(eq("test-bucket"), eq(entity.getObjectKey()), any(byte[].class), eq("application/pdf"));
	}

	@Test
	void updatesDatabaseAndMovesPdfWhenTicketPathChanges() {
		TicketEntity entity = ticket("ticket1", TicketStatus.RESERVADO);
		when(ticketRepository.findById("ticket1")).thenReturn(Optional.of(entity));
		when(ticketRepository.save(any(TicketEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

		TicketResponse updated = ticketService.update("ticket1",
				new UpdateTicketRequest("evento2", "usuario2", TicketStatus.VENDIDO));

		assertEquals("events/evento2/users/usuario2/ticket1.pdf", updated.objectKey());
		verify(ticketRepository).save(entity);
		verify(s3Service).delete("test-bucket", "events/evento1/users/usuario1/ticket1.pdf");
	}

	private TicketEntity ticket(String id, TicketStatus status) {
		return new TicketEntity(
				id,
				"evento1",
				"usuario1",
				status,
				Instant.parse("2026-11-09T12:00:00Z"),
				"events/evento1/users/usuario1/" + id + ".pdf",
				"correlation1");
	}
}
