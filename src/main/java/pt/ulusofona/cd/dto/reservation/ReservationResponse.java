package pt.ulusofona.cd.dto.reservation;

import lombok.Getter;
import lombok.Setter;
import pt.ulusofona.cd.model.ReservationStatus;

import java.time.Instant;
import java.util.UUID;

@Getter
@Setter
public class ReservationResponse {

    private UUID id;
    private UUID restaurantId;
    private UUID availabilitySlotId;
    private String customerName;
    private String customerEmail;
    private int seatsReserved;
    private ReservationStatus status;
    private Instant createdAt;
    private Instant updatedAt;
}
