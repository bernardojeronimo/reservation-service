package pt.ulusofona.cd.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import pt.ulusofona.cd.dto.comms.ReleaseSeatsRequest;

import java.util.UUID;

@FeignClient(name = "restaurant-capacity-client", url = "http://restaurant-service:8080")
public interface RestaurantCapacityClient {

    @PostMapping("/api/v1/restaurants/{id}/availability/release")
    void releaseSeats(
            @PathVariable("id") String id,
            @RequestBody ReleaseSeatsRequest request
    );

    @PostMapping("/api/v1/restaurants/{id}/availability/occupy")
    void occupySeats(
            @PathVariable("id") String id,
            @RequestBody ReleaseSeatsRequest request
    );
}
