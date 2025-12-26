package pt.ulusofona.cd.dto.comms;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@Data
@NoArgsConstructor
@AllArgsConstructor

public class ReleaseSeatsRequest {

    @NotNull(message = "Date required")
    private LocalDate date;

    @NotNull(message = "Start time required")
    private LocalTime startTime;

    @NotNull
    @Min(1)
    private int seatsToRelease;
}
