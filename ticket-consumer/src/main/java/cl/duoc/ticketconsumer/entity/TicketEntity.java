package cl.duoc.ticketconsumer.entity;

import java.time.Instant;

import cl.duoc.ticketconsumer.model.TicketStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "TICKETS_S8_ASYNC")
public class TicketEntity {

    @Id
    @Column(name = "TICKET_ID", length = 64, nullable = false)
    private String id;

    @Column(name = "EVENT_ID", length = 60, nullable = false)
    private String eventId;

    @Column(name = "USER_ID", length = 60, nullable = false)
    private String userId;

    @Enumerated(EnumType.STRING)
    @Column(name = "STATUS", length = 20, nullable = false)
    private TicketStatus status;

    @Column(name = "CREATED_AT", columnDefinition = "TIMESTAMP", nullable = false)
    private Instant createdAt;

    @Column(name = "OBJECT_KEY", length = 255, nullable = false)
    private String objectKey;

    @Column(name = "CORRELATION_ID", length = 64)
    private String correlationId;

    protected TicketEntity() {
    }

    public TicketEntity(
            String id,
            String eventId,
            String userId,
            TicketStatus status,
            Instant createdAt,
            String objectKey,
            String correlationId) {
        this.id = id;
        this.eventId = eventId;
        this.userId = userId;
        this.status = status;
        this.createdAt = createdAt;
        this.objectKey = objectKey;
        this.correlationId = correlationId;
    }

    public String getId() {
        return id;
    }

    public String getEventId() {
        return eventId;
    }

    public String getUserId() {
        return userId;
    }

    public TicketStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getObjectKey() {
        return objectKey;
    }

    public String getCorrelationId() {
        return correlationId;
    }
}
