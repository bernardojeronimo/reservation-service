package pt.ulusofona.cd.dto.comms;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ReservationEventPayload {

    private UUID reservationId;
    private UUID restaurantId;
    private UUID availabilitySlotId;
    private String customerName;
    private String customerEmail;
    private int seatsReserved;
}
