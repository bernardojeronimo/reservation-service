package pt.ulusofona.cd.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pt.ulusofona.cd.client.RestaurantAvailabilityClient;
import pt.ulusofona.cd.dto.comms.AvailabilitySlotResponse;
import pt.ulusofona.cd.dto.reservation.ReservationRequest;
import pt.ulusofona.cd.dto.reservation.ReservationResponse;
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

    // kafka
    private final ReservationEventProducer reservationEventProducer;

    @Transactional
    public ReservationResponse createReservation(ReservationRequest request) {

        AvailabilitySlotResponse slot;
        try {
            slot = restaurantAvailabilityClient.getById(request.getAvailabilitySlotId());
        } catch (Exception e) {
            throw new NotFoundException("Availability slot not found with id: " + request.getAvailabilitySlotId());
        }

        if (slot == null) {
            throw new NotFoundException("Availability slot not found with id: " + request.getAvailabilitySlotId());
        }

        if (!slot.getRestaurantId().equals(request.getRestaurantId())) {
            throw new IllegalArgumentException("Availability slot does not belong to restaurant: " + request.getRestaurantId());
        }

        if (slot.getSeatsAvailable() < request.getSeatsReserved()) {
            throw new IllegalArgumentException("Not enough seats available");
        }

        Reservation reservation = ReservationMapper.toEntity(request);
        Reservation saved = reservationRepository.save(reservation);

        reservationEventProducer.sendReservationCreated(new ReservationCreatedEvent(
                saved.getId(),
                saved.getRestaurantId(),
                saved.getAvailabilitySlotId(),
                saved.getSeatsReserved(),
                saved.getCustomerName(),
                saved.getCustomerEmail()
        ));

        return ReservationMapper.toResponse(saved);
    }

    public ReservationResponse getReservationById(UUID id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));
        return ReservationMapper.toResponse(reservation);
    }

    public List<ReservationResponse> getAllReservations(UUID restaurantId) {

        List<Reservation> reservations = (restaurantId == null)
                ? reservationRepository.findAll()
                : reservationRepository.findByRestaurantId(restaurantId);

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

        reservation.setStatus(ReservationStatus.CONFIRMED);
        Reservation saved = reservationRepository.save(reservation);

        reservationEventProducer.sendReservationConfirmed(new ReservationConfirmedEvent(
                saved.getId(),
                saved.getRestaurantId(),
                saved.getAvailabilitySlotId(),
                saved.getSeatsReserved()
        ));

        return ReservationMapper.toResponse(saved);
    }

    @Transactional
    public ReservationResponse cancelReservation(UUID id) {

        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Reservation not found with id: " + id));

        if (reservation.getStatus() == ReservationStatus.CANCELLED) {
            throw new IllegalArgumentException("Reservation already cancelled");
        }

        reservation.setStatus(ReservationStatus.CANCELLED);
        Reservation saved = reservationRepository.save(reservation);

        reservationEventProducer.sendReservationCancelled(new ReservationCancelledEvent(
                saved.getId(),
                saved.getRestaurantId(),
                saved.getAvailabilitySlotId(),
                saved.getSeatsReserved()
        ));

        return ReservationMapper.toResponse(saved);
    }
}
