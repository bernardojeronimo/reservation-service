package pt.ulusofona.cd.dto.comms;

import jakarta.validation.constraints.Min;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ReleaseSeatsRequest {

    @Min(1)
    private int seatsToRelease;
}
