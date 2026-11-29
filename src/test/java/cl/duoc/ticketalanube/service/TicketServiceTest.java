package cl.duoc.ticketalanube.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.fasterxml.jackson.databind.ObjectMapper;

import cl.duoc.ticketalanube.dto.CreateTicketRequest;
import cl.duoc.ticketalanube.dto.EventStatisticsResponse;
import cl.duoc.ticketalanube.dto.TicketResponse;
import cl.duoc.ticketalanube.exception.InvalidTicketException;
import cl.duoc.ticketalanube.exception.TicketNotFoundException;
import cl.duoc.ticketalanube.model.TicketStatus;

class TicketServiceTest {

	private AwsS3Service s3Service;
	private TicketService ticketService;

	@BeforeEach
	void setUp() {
		s3Service = org.mockito.Mockito.mock(AwsS3Service.class);
		ticketService = new TicketService(s3Service, new TicketPdfService(),
				new ObjectMapper().findAndRegisterModules());
		ReflectionTestUtils.setField(ticketService, "bucket", "test-bucket");
	}

	@Test
	void createsTicketAndStoresPdfAndMetadataInS3() {
		TicketResponse ticket = ticketService.create(new CreateTicketRequest("evento1", "usuario1", null));

		assertNotNull(ticket.id());
		assertEquals(TicketStatus.RESERVADO, ticket.status());
		assertEquals("events/evento1/users/usuario1/" + ticket.id() + ".pdf", ticket.objectKey());
		verify(s3Service).upload(eq("test-bucket"), eq(ticket.objectKey()), any(byte[].class), eq("application/pdf"));
		verify(s3Service).upload(eq("test-bucket"), eq("_ticket-metadata/" + ticket.id() + ".json"),
				any(byte[].class), eq("application/json"));
	}

	@Test
	void countsTicketsByStatusForAnEvent() throws Exception {
		List<TicketResponse> tickets = List.of(
				ticket("ticket1", TicketStatus.RESERVADO),
				ticket("ticket2", TicketStatus.VENDIDO),
				ticket("ticket3", TicketStatus.VENDIDO),
				ticket("ticket4", TicketStatus.CANCELADO));
		when(s3Service.listKeys("test-bucket", "_ticket-metadata/"))
				.thenReturn(List.of("_ticket-metadata/ticket1.json", "_ticket-metadata/ticket2.json",
						"_ticket-metadata/ticket3.json", "_ticket-metadata/ticket4.json"));
		ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
		for (TicketResponse ticket : tickets) {
			when(s3Service.download("test-bucket", "_ticket-metadata/" + ticket.id() + ".json"))
					.thenReturn(mapper.writeValueAsBytes(ticket));
		}

		EventStatisticsResponse statistics = ticketService.statistics("evento1");

		assertEquals(4, statistics.totalTickets());
		assertEquals(1, statistics.reservedTickets());
		assertEquals(2, statistics.soldTickets());
		assertEquals(1, statistics.cancelledTickets());
	}

	@Test
	void downloadsMatchingTicketsAsZip() throws Exception {
		TicketResponse firstTicket = ticket("ticket1", TicketStatus.RESERVADO);
		TicketResponse secondTicket = ticket("ticket2", TicketStatus.VENDIDO);
		byte[] firstPdf = "first ticket pdf".getBytes(StandardCharsets.UTF_8);
		byte[] secondPdf = "second ticket pdf".getBytes(StandardCharsets.UTF_8);
		when(s3Service.listKeys("test-bucket", "_ticket-metadata/"))
				.thenReturn(List.of("_ticket-metadata/ticket1.json", "_ticket-metadata/ticket2.json"));
		ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();
		when(s3Service.download("test-bucket", "_ticket-metadata/ticket1.json"))
				.thenReturn(mapper.writeValueAsBytes(firstTicket));
		when(s3Service.download("test-bucket", "_ticket-metadata/ticket2.json"))
				.thenReturn(mapper.writeValueAsBytes(secondTicket));
		when(s3Service.download("test-bucket", firstTicket.objectKey())).thenReturn(firstPdf);
		when(s3Service.download("test-bucket", secondTicket.objectKey())).thenReturn(secondPdf);

		byte[] archive = ticketService.downloadByEventOrUser("evento1", null);

		try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive))) {
			assertEquals("ticket1.pdf", zip.getNextEntry().getName());
			assertArrayEquals(firstPdf, zip.readAllBytes());
			assertEquals("ticket2.pdf", zip.getNextEntry().getName());
			assertArrayEquals(secondPdf, zip.readAllBytes());
			assertNull(zip.getNextEntry());
		}
	}

	@Test
	void requiresExactlyOneDownloadFilter() {
		assertThrows(InvalidTicketException.class, () -> ticketService.downloadByEventOrUser(null, null));
		assertThrows(InvalidTicketException.class, () -> ticketService.downloadByEventOrUser("evento1", "usuario1"));
	}

	@Test
	void reportsNotFoundWhenDownloadFilterMatchesNoTickets() {
		when(s3Service.listKeys("test-bucket", "_ticket-metadata/")).thenReturn(List.of());

		assertThrows(TicketNotFoundException.class, () -> ticketService.downloadByEventOrUser("evento1", null));
	}

	private TicketResponse ticket(String id, TicketStatus status) {
		return new TicketResponse(id, "evento1", "usuario1", status, Instant.parse("2026-11-09T12:00:00Z"),
				"events/evento1/users/usuario1/" + id + ".pdf");
	}
}
