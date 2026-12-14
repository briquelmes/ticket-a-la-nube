package cl.duoc.ticketalanube.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import cl.duoc.ticketalanube.entity.TicketEntity;
import cl.duoc.ticketalanube.model.TicketStatus;

@DataJpaTest
class TicketRepositoryTest {

	@Autowired
	private TicketRepository ticketRepository;

	@Test
	void filtersTicketsAndCountsEventStatisticsUsingH2() {
		ticketRepository.saveAll(List.of(
				ticket("ticket1", "event1", "user1", TicketStatus.RESERVADO),
				ticket("ticket2", "event1", "user2", TicketStatus.VENDIDO),
				ticket("ticket3", "event2", "user1", TicketStatus.CANCELADO)));
		ticketRepository.flush();

		assertEquals(1, ticketRepository.searchTickets("event1", "user1", TicketStatus.RESERVADO).size());
		assertEquals(2, ticketRepository.findByEventId("event1").size());
		assertEquals(2, ticketRepository.findByUserId("user1").size());
		assertEquals(1, ticketRepository.findByStatus(TicketStatus.VENDIDO).size());
		assertEquals(2, ticketRepository.countByEventId("event1"));
		assertEquals(1, ticketRepository.countByEventIdAndStatus("event1", TicketStatus.VENDIDO));
	}

	private TicketEntity ticket(String id, String eventId, String userId, TicketStatus status) {
		return new TicketEntity(
				id,
				eventId,
				userId,
				status,
				Instant.parse("2026-11-09T12:00:00Z"),
				"events/" + eventId + "/users/" + userId + "/" + id + ".pdf",
				"correlation-" + id);
	}
}
