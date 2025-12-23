package pt.ulusofona.cd.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import pt.ulusofona.cd.model.Reservation;

import java.util.List;
import java.util.UUID;

public interface ReservationRepository extends JpaRepository<Reservation, UUID> {

    List<Reservation> findByRestaurantId(UUID restaurantId);

    List<Reservation> findByAvailabilitySlotId(UUID availabilitySlotId);
}
