package pt.ulusofona.cd.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import pt.ulusofona.cd.dto.comms.AvailabilitySlotResponse;
import java.util.UUID;

@FeignClient(name = "restaurant-availability-client", url = "https://restaurant-service:8080")
public interface RestaurantAvailabilityClient {

    @GetMapping("/api/v1/availability/{id}")
    AvailabilitySlotResponse getById(@PathVariable("id") UUID availabilitySlotId);
}
