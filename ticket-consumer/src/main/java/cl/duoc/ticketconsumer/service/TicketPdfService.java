package cl.duoc.ticketconsumer.service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import cl.duoc.ticketconsumer.dto.TicketQueueMessage;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Service;

@Service
public class TicketPdfService {

    private static final String HEADER = "Ticket a la Nube - Comprobante de Evento";
    private static final float LEFT_MARGIN = 50;
    private static final float MAX_LINE_WIDTH = 500;

    public byte[] generate(TicketQueueMessage ticket) {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            PDType1Font font = new PDType1Font(Standard14Fonts.FontName.HELVETICA);

            try (PDPageContentStream content = new PDPageContentStream(document, page)) {
                float y = 740;
                y = writeWrapped(content, font, 16, y, HEADER);
                y -= 18;
                List<String> details = List.of(
                        "Ticket ID: " + value(ticket.ticketId()),
                        "Correlation ID: " + value(ticket.correlationId()),
                        "Evento: " + value(ticket.eventId()),
                        "Usuario: " + value(ticket.userId()),
                        "Estado: " + value(ticket.status()),
                        "Fecha de emisión: " + value(ticket.createdAt()));
                for (String detail : details) {
                    y = writeWrapped(content, font, 12, y, detail) - 8;
                }
            }

            document.save(output);
            return output.toByteArray();
        } catch (IOException exception) {
            throw new IllegalStateException("No se pudo generar el PDF del ticket", exception);
        }
    }

    private float writeWrapped(PDPageContentStream content, PDType1Font font, float fontSize, float y, String text)
            throws IOException {
        StringBuilder line = new StringBuilder();
        for (String word : text.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && font.getStringWidth(candidate) * fontSize / 1000 > MAX_LINE_WIDTH) {
                writeLine(content, font, fontSize, y, line.toString());
                y -= fontSize + 4;
                line.setLength(0);
            }
            if (!line.isEmpty()) {
                line.append(' ');
            }
            line.append(word);
        }
        if (!line.isEmpty()) {
            writeLine(content, font, fontSize, y, line.toString());
        }
        return y;
    }

    private void writeLine(PDPageContentStream content, PDType1Font font, float fontSize, float y, String text)
            throws IOException {
        content.beginText();
        content.setFont(font, fontSize);
        content.newLineAtOffset(LEFT_MARGIN, y);
        content.showText(text);
        content.endText();
    }

    private String value(Object value) {
        return value == null ? "" : value.toString();
    }
}
