CREATE TABLE IF NOT EXISTS reservation (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    restaurant_id UUID NOT NULL,
    availability_slot_id UUID NOT NULL,
    customer_name VARCHAR(255) NOT NULL,
    customer_email VARCHAR(255) NOT NULL,
    seats_reserved INT NOT NULL CHECK (seats_reserved > 0),
    status VARCHAR(16) NOT NULL
        CHECK (status IN ('PENDING', 'CONFIRMED', 'CANCELLED')),
    scheduled_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ
);

CREATE INDEX idx_reservations_restaurant_id
    ON reservation (restaurant_id);

CREATE INDEX idx_reservations_availability_slot_id
    ON reservation (availability_slot_id);

CREATE INDEX idx_reservations_status
    ON reservation (status);
