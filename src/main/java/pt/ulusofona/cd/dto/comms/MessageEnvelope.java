package pt.ulusofona.cd.dto.comms;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MessageEnvelope<T> {

    private UUID messageId;
    private String eventType;
    private String status;
    private Instant occurredAt;
    private String correlationId;
    private String causationId;
    private T payload;
}
