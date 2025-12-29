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
public class ReservationCancelledEventProducer {

    private final KafkaTemplate<String, Object> kafkaTemplate;

    @Value("${reservation.events.reservation-cancelled-events}")
    private String topic;

    public void sendReservationCancelledEvent(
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
                        "reservation.cancelled",
                        "CANCELLED",
                        Instant.now(),
                        correlationId,
                        causationId,
                        payload
                );

        kafkaTemplate.send(topic, payload.getReservationId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex == null) {
                        System.out.println("Sent reservation.cancelled -> " + payload.getReservationId().toString());
                    } else {
                        System.err.println("Failed to send reservation.cancelled: " + ex.getMessage());
                    }
                });
    }
}
