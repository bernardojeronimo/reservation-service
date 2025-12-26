package pt.ulusofona.cd.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import pt.ulusofona.cd.dto.comms.AvailabilitySlotDTO;

import java.time.LocalDate;
import java.util.List;

@FeignClient(name = "restaurant-availability-client", url = "http://restaurant-service:8080")
public interface RestaurantAvailabilityClient {
    @GetMapping("/api/v1/restaurant/{id}/availability")
    List<AvailabilitySlotDTO> getAvailability(
            @PathVariable String  id,
            @RequestParam String date,
            @RequestParam int partySize);
}
