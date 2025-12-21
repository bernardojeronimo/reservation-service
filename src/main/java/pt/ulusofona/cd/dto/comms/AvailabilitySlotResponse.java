package pt.ulusofona.cd.dto.comms;

import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Getter
@Setter
public class AvailabilitySlotResponse {
    private UUID id;
    private UUID restaurantId;
    private LocalDate availableDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private int capacity;
    private int seatsAvailable;
    private Instant createdAt;
    private Instant updatedAt;
}
