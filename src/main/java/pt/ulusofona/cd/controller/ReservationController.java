package pt.ulusofona.cd.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import pt.ulusofona.cd.dto.reservation.ReservationRequest;
import pt.ulusofona.cd.dto.reservation.ReservationResponse;
import pt.ulusofona.cd.service.ReservationService;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class ReservationController {

    private final ReservationService reservationService;

    @PostMapping("/reservations")
    public ResponseEntity<ReservationResponse> create(
            @Valid @RequestBody ReservationRequest request
    ) {
        ReservationResponse created = reservationService.createReservation(request);
        return ResponseEntity
                .created(URI.create("/api/v1/reservations/" + created.getId()))
                .body(created);
    }

    @GetMapping("/reservations/{id}")
    public ResponseEntity<ReservationResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(reservationService.getReservationById(id));
    }

    @GetMapping("/restaurants/{restaurantId}/reservations")
    public ResponseEntity<List<ReservationResponse>> listByRestaurant(
            @PathVariable UUID restaurantId
    ) {
        return ResponseEntity.ok(
                reservationService.getAllReservations(restaurantId)
        );
    }

    @PostMapping("/reservations/{id}/confirm")
    public ResponseEntity<ReservationResponse> confirm(@PathVariable UUID id) {
        return ResponseEntity.ok(reservationService.confirmReservation(id));
    }

    @PostMapping("/reservations/{id}/cancel")
    public ResponseEntity<ReservationResponse> cancel(@PathVariable UUID id) {
        return ResponseEntity.ok(reservationService.cancelReservation(id));
    }

    @PutMapping("/reservations/{id}")
    public ResponseEntity<ReservationResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody ReservationRequest request
    ) {
        return ResponseEntity.ok(reservationService.updateReservation(id, request));
    }

    @DeleteMapping("/reservations/{id}")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        reservationService.deleteReservation(id);
        return ResponseEntity.noContent().build();
    }
}
