package cl.duoc.ticketalanube.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import cl.duoc.ticketalanube.entity.TicketEntity;
import cl.duoc.ticketalanube.model.TicketStatus;

public interface TicketRepository extends JpaRepository<TicketEntity, String> {

	List<TicketEntity> findByEventId(String eventId);

	List<TicketEntity> findByUserId(String userId);

	List<TicketEntity> findByStatus(TicketStatus status);

	@Query("""
			SELECT ticket FROM TicketEntity ticket
			WHERE (:eventId IS NULL OR ticket.eventId = :eventId)
			AND (:userId IS NULL OR ticket.userId = :userId)
			AND (:status IS NULL OR ticket.status = :status)
			""")
	List<TicketEntity> searchTickets(
			@Param("eventId") String eventId,
			@Param("userId") String userId,
			@Param("status") TicketStatus status);

	long countByEventId(String eventId);

	long countByEventIdAndStatus(String eventId, TicketStatus status);
}
