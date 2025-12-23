package pt.ulusofona.cd.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import pt.ulusofona.cd.dto.comms.MessageEnvelope;

/**
 * Generic utility to convert between MessageEnvelope representations.
 * Used by Kafka producers and consumers.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MessageEnvelopeConverter {

    private final ObjectMapper objectMapper;

    /**
     * Converts a raw JSON string to a strongly-typed MessageEnvelope.
     *
     * @param json        Raw JSON from Kafka
     * @param payloadType Target payload class
     */
    public <T> MessageEnvelope<T> convertFromJson(String json, Class<T> payloadType) {
        try {
            TypeReference<MessageEnvelope<Object>> typeRef = new TypeReference<>() {};
            MessageEnvelope<Object> rawEnvelope =
                    objectMapper.readValue(json, typeRef);

            T typedPayload =
                    objectMapper.convertValue(rawEnvelope.getPayload(), payloadType);

            return new MessageEnvelope<>(
                    rawEnvelope.getMessageId(),
                    rawEnvelope.getEventType(),
                    rawEnvelope.getStatus(),
                    rawEnvelope.getOccurredAt(),
                    rawEnvelope.getCorrelationId(),
                    rawEnvelope.getCausationId(),
                    typedPayload
            );

        } catch (JsonProcessingException e) {
            log.error("Failed to parse JSON message: {}", json, e);
            throw new IllegalArgumentException("Invalid message format", e);
        } catch (Exception e) {
            log.error("Error converting message: {}", json, e);
            throw new RuntimeException("Error processing message", e);
        }
    }

    public String convertToJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize object to JSON: {}", obj, e);
            throw new IllegalArgumentException("Error serializing message to JSON", e);
        }
    }

    /**
     * Converts the payload inside a MessageEnvelope to a specific type.
     */
    public <T> MessageEnvelope<T> convertPayload(
            MessageEnvelope<?> envelope,
            Class<T> payloadType
    ) {
        if (envelope == null) return null;

        T typedPayload = convertRawPayload(envelope.getPayload(), payloadType);

        return new MessageEnvelope<>(
                envelope.getMessageId(),
                envelope.getEventType(),
                envelope.getStatus(),
                envelope.getOccurredAt(),
                envelope.getCorrelationId(),
                envelope.getCausationId(),
                typedPayload
        );
    }

    /**
     * Extracts only the payload from a MessageEnvelope and converts it.
     */
    public <T> T extractPayload(
            MessageEnvelope<?> envelope,
            Class<T> payloadType
    ) {
        if (envelope == null) return null;
        return convertRawPayload(envelope.getPayload(), payloadType);
    }

    /**
     * Internal helper to convert raw payload objects.
     */
    private <T> T convertRawPayload(Object rawPayload, Class<T> targetType) {
        if (rawPayload == null) {
            return null;
        }
        if (targetType.isInstance(rawPayload)) {
            return targetType.cast(rawPayload);
        }
        return objectMapper.convertValue(rawPayload, targetType);
    }
}
