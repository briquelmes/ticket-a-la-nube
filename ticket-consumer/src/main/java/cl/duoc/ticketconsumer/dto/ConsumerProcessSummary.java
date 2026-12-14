package cl.duoc.ticketconsumer.dto;

import java.util.List;

public record ConsumerProcessSummary(
        int processedCount,
        int failedToDlqCount,
        List<String> processedTicketIds,
        List<String> failedMessages) {
}
