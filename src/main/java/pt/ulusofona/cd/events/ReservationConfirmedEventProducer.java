package pt.ulusofona.cd.events;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import pt.ulusofona.cd.dto.comms.MessageEnvelope;
import pt.ulusofona.cd.dto.comms.ReservationEventPayload;
import pt.ulusofona.cd.model.Reservation;
import pt.ulusofona.cd.util.MessageEnvelopeConverter;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReservationConfirmedEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final MessageEnvelopeConverter converter;

    @Value("${reservation.events.reservation-confirmed-events}")
    private String topic;

    public void sendReservationConfirmedEvent(
            Reservation reservation,
            String correlationId,
            String causationId
    ) {

        ReservationEventPayload payload = new ReservationEventPayload(
                reservation.getId(),
                reservation.getRestaurantId(),
                reservation.getAvailabilitySlotId(),
                reservation.getCustomerName(),
                reservation.getCustomerEmail(),
                reservation.getSeatsReserved()
        );

        MessageEnvelope<ReservationEventPayload> event =
                new MessageEnvelope<>(
                        UUID.randomUUID(),
                        "reservation.confirmed",
                        "CONFIRMED",
                        Instant.now(),
                        correlationId,
                        causationId,
                        payload
                );

        String key = reservation.getId().toString();
        String message = converter.convertToJson(event);

        kafkaTemplate.send(topic, key, message)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        System.out.println("Sent reservation.confirmed -> " + key);
                    } else {
                        System.err.println("Failed to send reservation.confirmed: " + ex.getMessage());
                    }
                });
    }
}
