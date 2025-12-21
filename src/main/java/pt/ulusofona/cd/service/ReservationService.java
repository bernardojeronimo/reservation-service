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
import pt.ulusofona.cd.exception.NotFoundException;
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

    @Transactional
    public ReservationResponse createReservation(ReservationRequest request) {

        AvailabilitySlotResponse slot;
        try {
            slot = restaurantAvailabilityClient.getById(request.getAvailabilitySlotId());
        } catch (Exception e) {
            throw new NotFoundException("Availability slot not found with id: " + request.getAvailabilitySlotId());
        }

        if (!slot.getRestaurantId().equals(request.getRestaurantId())) {
            throw new IllegalArgumentException("Availability slot does not belong to restaurant: " + request.getRestaurantId());
        }

        if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
            throw new IllegalArgumentException("Not enough seats available");
        }

        Reservation reservation = new Reservation();
        reservation.setRestaurantId(request.getRestaurantId());
        reservation.setAvailabilitySlotId(request.getAvailabilitySlotId());
        reservation.setCustomerName(request.getCustomerName());
        reservation.setCustomerEmail(request.getCustomerEmail());
        reservation.setSeatsReserved(request.getSeatsReserved());
        reservation.setStatus(ReservationStatus.PENDING);

        Reservation saved = reservationRepository.save(reservation);

        ReservationResponse response = new ReservationResponse();
        response.setId(saved.getId());
        response.setRestaurantId(saved.getRestaurantId());
        response.setAvailabilitySlotId(saved.getAvailabilitySlotId());
        response.setCustomerName(saved.getCustomerName());
        response.setCustomerEmail(saved.getCustomerEmail());
        response.setSeatsReserved(saved.getSeatsReserved());
        response.setStatus(saved.getStatus());
        response.setCreatedAt(saved.getCreatedAt());
        response.setUpdatedAt(saved.getUpdatedAt());
        return response;
    }

    public ReservationResponse getReservationById(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        ReservationResponse response = new ReservationResponse();
        response.setId(reservation.getId());
        response.setRestaurantId(reservation.getRestaurantId());
        response.setAvailabilitySlotId(reservation.getAvailabilitySlotId());
        response.setCustomerName(reservation.getCustomerName());
        response.setCustomerEmail(reservation.getCustomerEmail());
        response.setSeatsReserved(reservation.getSeatsReserved());
        response.setStatus(reservation.getStatus());
        response.setCreatedAt(reservation.getCreatedAt());
        response.setUpdatedAt(reservation.getUpdatedAt());
        return response;
    }

    public List<ReservationResponse> getAllReservations(UUID restaurantId) {

        List<Reservation> reservations = (restaurantId == null)
                ? reservationRepository.findAll()
                : reservationRepository.findByRestaurantId(restaurantId);

        return reservations.stream().map(reservation -> {
            ReservationResponse response = new ReservationResponse();
            response.setId(reservation.getId());
            response.setRestaurantId(reservation.getRestaurantId());
            response.setAvailabilitySlotId(reservation.getAvailabilitySlotId());
            response.setCustomerName(reservation.getCustomerName());
            response.setCustomerEmail(reservation.getCustomerEmail());
            response.setSeatsReserved(reservation.getSeatsReserved());
            response.setStatus(reservation.getStatus());
            response.setCreatedAt(reservation.getCreatedAt());
            response.setUpdatedAt(reservation.getUpdatedAt());
            return response;
        }).toList();
    }

    @Transactional
    public ReservationResponse updateReservation(UUID id, ReservationRequest request) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new IllegalArgumentException("Only PENDING reservations can be updated");
        }

        AvailabilitySlotResponse slot;
        try {
            slot = restaurantAvailabilityClient.getById(request.getAvailabilitySlotId());
        } catch (Exception e) {
            throw new NotFoundException("Availability slot not found with id: " + request.getAvailabilitySlotId());
        }

        if (!slot.getRestaurantId().equals(request.getRestaurantId())) {
            throw new IllegalArgumentException("Availability slot does not belong to restaurant");
        }

        if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
            throw new IllegalArgumentException("Not enough seats available");
        }

        reservation.setRestaurantId(request.getRestaurantId());
        reservation.setAvailabilitySlotId(request.getAvailabilitySlotId());
        reservation.setCustomerName(request.getCustomerName());
        reservation.setCustomerEmail(request.getCustomerEmail());
        reservation.setSeatsReserved(request.getSeatsReserved());

        Reservation saved = reservationRepository.save(reservation);

        ReservationResponse response = new ReservationResponse();
        response.setId(saved.getId());
        response.setRestaurantId(saved.getRestaurantId());
        response.setAvailabilitySlotId(saved.getAvailabilitySlotId());
        response.setCustomerName(saved.getCustomerName());
        response.setCustomerEmail(saved.getCustomerEmail());
        response.setSeatsReserved(saved.getSeatsReserved());
        response.setStatus(saved.getStatus());
        response.setCreatedAt(saved.getCreatedAt());
        response.setUpdatedAt(saved.getUpdatedAt());
        return response;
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

        AvailabilitySlotResponse slot;
        try {
            slot = restaurantAvailabilityClient.getById(reservation.getAvailabilitySlotId());
        } catch (Exception e) {
            throw new NotFoundException("Availability slot not found");
        }

        if (slot.getSeatsAvailable() < reservation.getSeatsReserved()) {
            throw new IllegalArgumentException("Not enough seats available");
        }

        reservation.setStatus(ReservationStatus.CONFIRMED);
        Reservation saved = reservationRepository.save(reservation);

        ReservationResponse response = new ReservationResponse();
        response.setId(saved.getId());
        response.setRestaurantId(saved.getRestaurantId());
        response.setAvailabilitySlotId(saved.getAvailabilitySlotId());
        response.setCustomerName(saved.getCustomerName());
        response.setCustomerEmail(saved.getCustomerEmail());
        response.setSeatsReserved(saved.getSeatsReserved());
        response.setStatus(saved.getStatus());
        response.setCreatedAt(saved.getCreatedAt());
        response.setUpdatedAt(saved.getUpdatedAt());
        return response;
    }

    @Transactional
    public ReservationResponse cancelReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new IllegalArgumentException("Reservation already cancelled");
        }

        if (reservation.getStatus() == ReservationStatus.CONFIRMED) {
            ReleaseSeatsRequest req = new ReleaseSeatsRequest();
            req.setSeatsToRelease(reservation.getSeatsReserved());
            restaurantCapacityClient.releaseSeats(reservation.getAvailabilitySlotId(), req);
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);

        ReservationResponse response = new ReservationResponse();
        response.setId(saved.getId());
        response.setRestaurantId(saved.getRestaurantId());
        response.setAvailabilitySlotId(saved.getAvailabilitySlotId());
        response.setCustomerName(saved.getCustomerName());
        response.setCustomerEmail(saved.getCustomerEmail());
        response.setSeatsReserved(saved.getSeatsReserved());
        response.setStatus(saved.getStatus());
        response.setCreatedAt(saved.getCreatedAt());
        response.setUpdatedAt(saved.getUpdatedAt());
        return response;
    }
}
