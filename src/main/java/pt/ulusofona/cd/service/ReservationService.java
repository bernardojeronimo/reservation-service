package pt.ulusofona.cd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ulusofona.cd.client.RestaurantAvailabilityClient;
import pt.ulusofona.cd.client.RestaurantCapacityClient;
import pt.ulusofona.cd.dto.comms.AvailabilitySlotResponse;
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
    public ReservationResponse createReservation(ReservationRequest request) {

        AvailabilitySlotResponse slot = fetchSlotOrThrow(request.getAvailabilitySlotId());

        if (!slot.getRestaurantId().equals(request.getRestaurantId())) {
            throw new IllegalArgumentException(
                    "Availability slot does not belong to restaurant: " + request.getRestaurantId()
            );
        }

        if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
            throw new ConflictException("Not enough seats available for this slot");
        }

        Reservation reservation = ReservationMapper.toEntity(request);
        reservation.setStatus(ReservationStatus.PENDING);

        Reservation saved = reservationRepository.save(reservation);

        // reservation.created
        reservationCreatedEventProducer.sendReservationCreatedEvent(
                saved,
                saved.getId().toString() // correlation id
        );

        return ReservationMapper.toResponse(saved);
    }

    public ReservationResponse getReservationById(UUID id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));
        return ReservationMapper.toResponse(reservation);
    }

    public List<ReservationResponse> getAllReservations(UUID restaurantId) {

        List<Reservation> reservations;

        if (restaurantId == null) {
            reservations = reservationRepository.findAll();
        } else {
            reservations = reservationRepository.findByRestaurantId(restaurantId);
        }

        return reservations.stream()
                .map(ReservationMapper::toResponse)
                .toList();
    }

    @Transactional
    public ReservationResponse updateReservation(UUID id, ReservationRequest request) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalArgumentException("Only PENDING reservations can be updated");
        }

        AvailabilitySlotResponse slot = fetchSlotOrThrow(request.getAvailabilitySlotId());

        if (!slot.getRestaurantId().equals(request.getRestaurantId())) {
            throw new IllegalArgumentException(
                    "Availability slot does not belong to restaurant: " + request.getRestaurantId()
            );
        }

        if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
            throw new ConflictException("Not enough seats available for this slot");
        }

        reservation.setRestaurantId(request.getRestaurantId());
        reservation.setAvailabilitySlotId(request.getAvailabilitySlotId());
        reservation.setCustomerName(request.getCustomerName());
        reservation.setCustomerEmail(request.getCustomerEmail());
        reservation.setSeatsReserved(request.getSeatsReserved());

        Reservation saved = reservationRepository.save(reservation);
        return ReservationMapper.toResponse(saved);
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
    public ReservationResponse confirmReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalArgumentException("Only PENDING reservations can be confirmed");
        }

        AvailabilitySlotResponse slot = fetchSlotOrThrow(reservation.getAvailabilitySlotId());

        if (!slot.getRestaurantId().equals(reservation.getRestaurantId())) {
            throw new ConflictException("Slot no longer belongs to the restaurant of this reservation");
        }

        if (slot.getSeatsAvailable() < reservation.getSeatsReserved()) {
            throw new ConflictException("Slot became unavailable before confirmation");
        }

        reservation.setStatus(ReservationStatus.CONFIRMED);
        Reservation saved = reservationRepository.save(reservation);

        //  reservation.confirmed
        reservationConfirmedEventProducer.sendReservationConfirmedEvent(
                saved,
                saved.getId().toString(), // correlation id
                id.toString() // causation id
        );

        return ReservationMapper.toResponse(saved);
    }

    @Transactional
    public ReservationResponse cancelReservation(UUID id) {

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
                        reservation.getAvailabilitySlotId(),
                        new ReleaseSeatsRequest(reservation.getSeatsReserved())
                );
            } catch (Exception e) {
                throw new ConflictException("Failed to release seats in Restaurant Service");
            }
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);

        // reservation.cancelled
        reservationCancelledEventProducer.sendReservationCancelledEvent(
                saved,
                saved.getId().toString(), // correlation id
                id.toString() // causation id
        );

        return ReservationMapper.toResponse(saved);
    }

    private AvailabilitySlotResponse fetchSlotOrThrow(UUID availabilitySlotId) {
        try {
            AvailabilitySlotResponse slot = restaurantAvailabilityClient.getById(availabilitySlotId);
            if (slot == null) {
                throw new NotFoundException("Availability slot not found with id: " + availabilitySlotId);
            }
            return slot;
        } catch (NotFoundException e) {
            throw e;
        } catch (Exception e) {
            throw new NotFoundException("Availability slot not found with id: " + availabilitySlotId);
        }
    }
}
