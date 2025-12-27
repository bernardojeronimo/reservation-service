package pt.ulusofona.cd.mapper;

import pt.ulusofona.cd.dto.reservation.ReservationRequest;
import pt.ulusofona.cd.dto.reservation.ReservationResponse;
import pt.ulusofona.cd.model.Reservation;
import pt.ulusofona.cd.model.ReservationStatus;

public class ReservationMapper {

    public static Reservation toEntity(ReservationRequest dto) {
        Reservation r = new Reservation();
        r.setRestaurantId(dto.getRestaurantId());
        r.setAvailabilitySlotId(dto.getAvailabilitySlotId());
        r.setCustomerName(dto.getCustomerName());
        r.setCustomerEmail(dto.getCustomerEmail());
        r.setSeatsReserved(dto.getSeatsReserved());
        r.setDateReserved(dto.getDateReserved());
        r.setTimeReserved(dto.getTimeReserved());
        r.setStatus(ReservationStatus.PENDING);
        return r;
    }

    public static ReservationResponse toResponse(Reservation r) {
        ReservationResponse resp = new ReservationResponse();
        resp.setId(r.getId());
        resp.setRestaurantId(r.getRestaurantId());
        resp.setAvailabilitySlotId(r.getAvailabilitySlotId());
        resp.setCustomerName(r.getCustomerName());
        resp.setCustomerEmail(r.getCustomerEmail());
        resp.setSeatsReserved(r.getSeatsReserved());
        resp.setDateReserved(r.getDateReserved());
        resp.setTimeReserved(r.getTimeReserved());
        resp.setStatus(r.getStatus());
        resp.setCreatedAt(r.getCreatedAt());
        resp.setUpdatedAt(r.getUpdatedAt());
        return resp;
    }
}
