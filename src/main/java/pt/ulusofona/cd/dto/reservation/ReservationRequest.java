package pt.ulusofona.cd.dto.reservation;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ReservationRequest {

    @NotNull
    private UUID restaurantId;

    @NotNull
    private UUID availabilitySlotId;

    @NotBlank
    @Size(min = 2, max = 255)
    private String customerName;

    @NotBlank
    @Email
    private String customerEmail;

    @Min(1)
    private int seatsReserved;
}
