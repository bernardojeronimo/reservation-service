package pt.ulusofona.cd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ulusofona.cd.client.RestaurantAvailabilityClient;
import pt.ulusofona.cd.client.RestaurantCapacityClient;
import pt.ulusofona.cd.dto.comms.AvailabilitySlotDTO;
import pt.ulusofona.cd.dto.comms.ReleaseSeatsRequest;
import pt.ulusofona.cd.dto.reservation.ReservationRequest;
import pt.ulusofona.cd.events.ReservationCancelledEventProducer;
import pt.ulusofona.cd.events.ReservationConfirmedEventProducer;
import pt.ulusofona.cd.events.ReservationCreatedEventProducer;
import pt.ulusofona.cd.exception.ConflictException;
import pt.ulusofona.cd.exception.InvalidDataException;
import pt.ulusofona.cd.exception.NotFoundException;
import pt.ulusofona.cd.mapper.ReservationMapper;
import pt.ulusofona.cd.model.Reservation;
import pt.ulusofona.cd.model.ReservationStatus;
import pt.ulusofona.cd.repository.ReservationRepository;

import java.time.LocalDate;
import java.time.LocalTime;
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

        validateSlot(
                request.getRestaurantId(),
                request.getAvailabilitySlotId(),
                request.getDateReserved(),
                request.getTimeReserved(),
                request.getSeatsReserved()
        );
        Reservation reservation = ReservationMapper.toEntity(request);
        reservation.setStatus(ReservationStatus.PENDING);

        Reservation savedReservation = reservationRepository.save(reservation);

        reservationCreatedEventProducer.sendReservationCreatedEvent(
                savedReservation,
                savedReservation.getId().toString() // correlation id
        );
        return savedReservation;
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

        validateSlot(
                request.getRestaurantId(),
                request.getAvailabilitySlotId(),
                request.getDateReserved(),
                request.getTimeReserved(),
                request.getSeatsReserved()
        );

        reservation.setRestaurantId(request.getRestaurantId());
        reservation.setAvailabilitySlotId(request.getAvailabilitySlotId());
        reservation.setCustomerName(request.getCustomerName());
        reservation.setCustomerEmail(request.getCustomerEmail());
        reservation.setSeatsReserved(request.getSeatsReserved());
        reservation.setDateReserved(request.getDateReserved());
        reservation.setTimeReserved(request.getTimeReserved());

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

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            throw new IllegalArgumentException("Reservation already confirmed");
        }

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalArgumentException("Only PENDING reservations can be confirmed");
        }
        validateSlot(
                reservation.getRestaurantId(),
                reservation.getAvailabilitySlotId(),
                reservation.getDateReserved(),
                reservation.getTimeReserved(),
                reservation.getSeatsReserved()
        );

        restaurantCapacityClient.occupySeats(reservation.getRestaurantId().toString(),
                new ReleaseSeatsRequest(reservation.getDateReserved(), reservation.getTimeReserved(),reservation.getSeatsReserved())
        );

        reservation.setStatus(ReservationStatus.CONFIRMED);
        Reservation savedReservation = reservationRepository.save(reservation);

        //  reservation.confirmed
        reservationConfirmedEventProducer.sendReservationConfirmedEvent(
                savedReservation,
                savedReservation.getId().toString(), // correlation id
                id.toString() // causation id
        );

        return savedReservation;
    }

    @Transactional
    public Reservation cancelReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new IllegalArgumentException("Reservation already cancelled");
        }


        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            try {
                restaurantCapacityClient.releaseSeats(
                        reservation.getRestaurantId().toString(),
                        new ReleaseSeatsRequest(reservation.getDateReserved(), reservation.getTimeReserved(), reservation.getSeatsReserved())
                );
            } catch (Exception e) {
                throw new InvalidDataException("Failed to release seats in Restaurant Service");
            }
        }

        reservation.setStatus(ReservationStatus.CANCELLED);

        Reservation savedReservation = reservationRepository.save(reservation);

        // reservation.cancelled
        reservationCancelledEventProducer.sendReservationCancelledEvent(
                savedReservation,
                savedReservation.getId().toString(), // correlation id
                id.toString() // causation id
        );

        return savedReservation;
    }

    private void validateSlot(UUID restaurantId, UUID availabilitySlotId, LocalDate dateReserved, LocalTime timeReserved, int seatsReserved) {
        List<AvailabilitySlotDTO> slots = restaurantAvailabilityClient.getAvailability(
                restaurantId.toString(),
                dateReserved.toString(),
                seatsReserved
        );

        boolean slotFound = false;

        if (slots.isEmpty()) {
            throw new ConflictException("No availability slots found for the given restaurant, date, and seats requested");
        }

        for (AvailabilitySlotDTO slot : slots) {
            if (slot.getId().equals(availabilitySlotId)) {

                slotFound = true;

                boolean isTooEarly = timeReserved.isBefore(slot.getStartTime());
                boolean isTooLate = !timeReserved.isBefore(slot.getEndTime());

                if (isTooEarly || isTooLate) {
                    throw new IllegalArgumentException(
                            "Invalid time. The slot is available from " + slot.getStartTime() +
                                    " to " + slot.getEndTime() + ", but requested " + timeReserved
                    );
                }
                break;
            }
        }
        if (!slotFound) {
            throw new IllegalArgumentException(
                    "The availability slot " + availabilitySlotId +
                            " does not belong to restaurant " + restaurantId.toString() +
                            " or is not valid for date " + dateReserved
            );
        }
    }

}
