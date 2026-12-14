package cl.duoc.ticketconsumer.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;

@Service
public class AwsS3Service {

    private final S3Client s3Client;
    private final String bucket;

    public AwsS3Service(S3Client s3Client, @Value("${ticket.storage.bucket}") String bucket) {
        this.s3Client = s3Client;
        this.bucket = bucket;
    }

    public String uploadTicketPdf(String eventId, String userId, String ticketId, byte[] pdf) {
        String objectKey = "events/" + eventId + "/users/" + userId + "/" + ticketId + ".pdf";
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(bucket)
                .key(objectKey)
                .contentType("application/pdf")
                .contentLength((long) pdf.length)
                .build();
        s3Client.putObject(request, RequestBody.fromBytes(pdf));
        return objectKey;
    }
}
