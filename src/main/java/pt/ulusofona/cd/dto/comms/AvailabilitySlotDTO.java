package pt.ulusofona.cd.dto.comms;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilitySlotDTO {

    private UUID id;

    @NotNull(message = "Associated restaurant required")
    private UUID restaurantId;

    @NotNull(message = "Available date required")
    private LocalDate availableDate;

    @NotNull(message = "Start date required")
    private LocalTime startTime;

    @NotNull(message = "End date required")
    private LocalTime endTime;

    @Min(0)
    @NotNull(message = "Capacity required")
    private int capacity;

    @Min(0)
    private int seatsAvailable;

    private Instant createdAt;
    private Instant updatedAt;
}

