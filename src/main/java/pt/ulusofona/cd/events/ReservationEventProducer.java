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
public class ReservationEventProducer {

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final MessageEnvelopeConverter converter;

    @Value("${reservation.events.reservation-created-events}")
    private String reservationCreatedTopic;

    @Value("${reservation.events.reservation-confirmed-events}")
    private String reservationConfirmedTopic;

    @Value("${reservation.events.reservation-cancelled-events}")
    private String reservationCancelledTopic;

    public void sendReservationCreatedEvent(Reservation reservation, String correlationId) {
        sendEvent(
                reservationCreatedTopic,
                "reservation.created",
                "PENDING",
                reservation,
                correlationId,
                null
        );
    }

    public void sendReservationConfirmedEvent(
            Reservation reservation,
            String correlationId,
            String causationId
    ) {
        sendEvent(
                reservationConfirmedTopic,
                "reservation.confirmed",
                "CONFIRMED",
                reservation,
                correlationId,
                causationId
        );
    }

    public void sendReservationCancelledEvent(
            Reservation reservation,
            String correlationId,
            String causationId
    ) {
        sendEvent(
                reservationCancelledTopic,
                "reservation.cancelled",
                "CANCELLED",
                reservation,
                correlationId,
                causationId
        );
    }

    private void sendEvent(
            String topic,
            String eventType,
            String status,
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
                        UUID.randomUUID(),   // messageId
                        eventType,
                        status,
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
                        System.out.println("Sent message=[" + eventType + "] key=" + key);
                    } else {
                        System.err.println(
                                "Unable to send message=[" + eventType + "] due to: " + ex.getMessage()
                        );
                    }
                });
    }
}
