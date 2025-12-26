package pt.ulusofona.cd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ulusofona.cd.client.RestaurantAvailabilityClient;
import pt.ulusofona.cd.client.RestaurantCapacityClient;
import pt.ulusofona.cd.dto.comms.AvailabilitySlotDTO;
import pt.ulusofona.cd.dto.comms.ReleaseSeatsRequest;
import pt.ulusofona.cd.dto.reservation.ReservationRequest;
import pt.ulusofona.cd.dto.reservation.ReservationResponse;
import pt.ulusofona.cd.events.ReservationCancelledEventProducer;
import pt.ulusofona.cd.events.ReservationConfirmedEventProducer;
import pt.ulusofona.cd.events.ReservationCreatedEventProducer;
import pt.ulusofona.cd.exception.ConflictException;
import pt.ulusofona.cd.exception.NotFoundException;
import pt.ulusofona.cd.mapper.ReservationMapper;
import pt.ulusofona.cd.model.Reservation;
import pt.ulusofona.cd.model.ReservationStatus;
import pt.ulusofona.cd.repository.ReservationRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReservationService {

    private final ReservationRepository reservationRepository;

    private final RestaurantAvailabilityClient restaurantAvailabilityClient;
    private final RestaurantCapacityClient restaurantCapacityClient;

    // kafka 3 producers
    private final ReservationCreatedEventProducer reservationCreatedEventProducer;
    private final ReservationConfirmedEventProducer reservationConfirmedEventProducer;
    private final ReservationCancelledEventProducer reservationCancelledEventProducer;

    @Transactional
    public Reservation createReservation(ReservationRequest request) {
        List<AvailabilitySlotDTO> slots = restaurantAvailabilityClient.getAvailability(
                request.getRestaurantId().toString(),
                request.getScheduledAt().toLocalDate().toString(),
                request.getSeatsReserved()
        );

        for (AvailabilitySlotDTO slot : slots) {
            if (slot.getId().equals(request.getAvailabilitySlotId())) {
                throw new IllegalArgumentException(
                        "Availability slot does not belong to restaurant: " + request.getRestaurantId()
                );
            }
            if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
                throw new ConflictException("Not enough seats available for this slot");
            }
        }
        Reservation reservation = ReservationMapper.toEntity(request);
        reservation.setStatus(ReservationStatus.PENDING);

        Reservation result = reservationRepository.save(reservation);

        // reservation.created
        reservationCreatedEventProducer.sendReservationCreatedEvent(
                result,
                result.getId().toString() // correlation id
        );

        return result;
    }

    public Reservation getReservationById(UUID id) {
        return reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));
    }

    public List<Reservation> getAllReservations() {
        return reservationRepository.findAll();
    }

    @Transactional
    public Reservation updateReservation(UUID id, ReservationRequest request) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalArgumentException("Only PENDING reservations can be updated");
        }

        List<AvailabilitySlotDTO> slots = restaurantAvailabilityClient.getAvailability(
                request.getRestaurantId().toString(),
                request.getScheduledAt().toLocalDate().toString(),
                request.getSeatsReserved()
        );

        for (AvailabilitySlotDTO slot : slots) {
            if (slot.getId().equals(request.getAvailabilitySlotId())) {
                throw new IllegalArgumentException(
                        "Availability slot does not belong to restaurant: " + request.getRestaurantId()
                );
            }
            if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
                throw new ConflictException("Not enough seats available for this slot");
            }
        }

        reservation.setRestaurantId(request.getRestaurantId());
        reservation.setAvailabilitySlotId(request.getAvailabilitySlotId());
        reservation.setCustomerName(request.getCustomerName());
        reservation.setCustomerEmail(request.getCustomerEmail());
        reservation.setSeatsReserved(request.getSeatsReserved());
        reservation.setScheduledAt(request.getScheduledAt());

        return reservationRepository.save(reservation);
    }

    @Transactional
    public void deleteReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            throw new IllegalArgumentException("Cannot delete a CONFIRMED reservation");
        }

        reservationRepository.delete(reservation);
    }

    @Transactional
    public Reservation confirmReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalArgumentException("Only PENDING reservations can be confirmed");
        }

        List<AvailabilitySlotDTO> slots = restaurantAvailabilityClient.getAvailability(
                reservation.getAvailabilitySlotId().toString(),
                reservation.getScheduledAt().toLocalDate().toString(),
                reservation.getSeatsReserved()
        );

        for (AvailabilitySlotDTO slot : slots){
            if (slot.getId().equals(reservation.getAvailabilitySlotId())) {
                throw new IllegalArgumentException(
                        "Availability slot does not belong to restaurant: " + reservation.getRestaurantId()
                );
            }
            if (slot.getSeatsAvailable() < reservation.getSeatsReserved()) {
                throw new ConflictException("Slot became unavailable before confirmation");
            }
        }

        restaurantCapacityClient.releaseSeats(reservation.getRestaurantId().toString(),
                new ReleaseSeatsRequest(reservation.getScheduledAt().toLocalDate(), reservation.getScheduledAt().toLocalTime(),reservation.getSeatsReserved())
        );

        //  reservation.confirmed
        reservationConfirmedEventProducer.sendReservationConfirmedEvent(
                reservation,
                reservation.getId().toString(), // correlation id
                id.toString() // causation id
        );

        reservation.setStatus(ReservationStatus.CONFIRMED);

        return reservationRepository.save(reservation);
    }

    @Transactional
    public Reservation cancelReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new IllegalArgumentException("Reservation already cancelled");
        }

        if (reservation.getStatus() != ReservationStatus.PENDING
                && reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new IllegalArgumentException("Only PENDING or CONFIRMED reservations can be cancelled");
        }

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            try {
                restaurantCapacityClient.releaseSeats(
                        reservation.getRestaurantId().toString(),
                        new ReleaseSeatsRequest(reservation.getScheduledAt().toLocalDate(), reservation.getScheduledAt().toLocalTime(), reservation.getSeatsReserved())
                );
            } catch (Exception e) {
                throw new ConflictException("Failed to release seats in Restaurant Service");
            }
        }

        reservation.setStatus(ReservationStatus.CANCELLED);

        // reservation.cancelled
        reservationCancelledEventProducer.sendReservationCancelledEvent(
                reservation,
                reservation.getId().toString(), // correlation id
                id.toString() // causation id
        );

        return reservationRepository.save(reservation);
    }
}
