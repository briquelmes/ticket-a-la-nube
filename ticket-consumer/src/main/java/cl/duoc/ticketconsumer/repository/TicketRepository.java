package cl.duoc.ticketconsumer.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import cl.duoc.ticketconsumer.entity.TicketEntity;

public interface TicketRepository extends JpaRepository<TicketEntity, String> {
}
