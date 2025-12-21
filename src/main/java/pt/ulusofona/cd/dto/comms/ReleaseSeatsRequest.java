package pt.ulusofona.cd.dto.comms;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ReleaseSeatsRequest {

    @Min(1)
    private int seatsToRelease;
}
