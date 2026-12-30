CREATE TABLE IF NOT EXISTS service_config (
    singleton boolean PRIMARY KEY CHECK (singleton),
    identity_provider text NOT NULL,
    seeded_until date NOT NULL
);

CREATE TABLE IF NOT EXISTS properties (
    id text PRIMARY KEY,
    owner_uid text NOT NULL
);

-- The current catalog sells exactly one unit type per property.
CREATE TABLE IF NOT EXISTS unit_types (
    id text PRIMARY KEY,
    property_id text UNIQUE NOT NULL REFERENCES properties(id),
    rooms integer NOT NULL CHECK (rooms > 0),
    capacity integer NOT NULL CHECK (capacity > 0),
    fee bigint NOT NULL CHECK (fee >= 0)
);

CREATE TABLE IF NOT EXISTS inventory_nights (
    unit_id text REFERENCES unit_types(id),
    night date,
    rate bigint NOT NULL CHECK (rate BETWEEN 10000 AND 100000000),
    sellable integer NOT NULL CHECK (sellable > 0),
    remaining integer NOT NULL CHECK (remaining BETWEEN 0 AND sellable),
    blocked boolean NOT NULL DEFAULT false,
    luggage_from integer NOT NULL CHECK (luggage_from BETWEEN 0 AND 23),
    check_in_from integer NOT NULL CHECK (check_in_from BETWEEN luggage_from AND 23),
    updated date NOT NULL,
    PRIMARY KEY (unit_id, night)
);

-- The offer snapshot preserves the accepted prices and arrival policy across host edits.
CREATE TABLE IF NOT EXISTS quotes (
    id uuid PRIMARY KEY,
    guest_uid text NOT NULL,
    unit_id text NOT NULL REFERENCES unit_types(id),
    offer jsonb NOT NULL,
    arrival_hour integer NOT NULL CHECK (arrival_hour BETWEEN 0 AND 23),
    expires_at bigint NOT NULL,
    UNIQUE (guest_uid, id)
);

CREATE TABLE IF NOT EXISTS trips (
    id uuid PRIMARY KEY,
    guest_uid text NOT NULL,
    request_key text NOT NULL,
    quote_id uuid UNIQUE NOT NULL,
    status text NOT NULL CHECK (status IN
        ('PENDING', 'CONFIRMED', 'WITHDRAWN', 'REJECTED', 'CANCELLED', 'EXPIRED', 'COMPLETED')),
    created_at bigint NOT NULL,
    deadline bigint NOT NULL CHECK (deadline > created_at),
    checkout_at bigint NOT NULL CHECK (checkout_at > deadline),
    FOREIGN KEY (guest_uid, quote_id) REFERENCES quotes(guest_uid, id),
    UNIQUE (guest_uid, request_key)
);

CREATE INDEX IF NOT EXISTS pending_deadlines ON trips (deadline) WHERE status = 'PENDING';
CREATE INDEX IF NOT EXISTS due_checkouts ON trips (checkout_at) WHERE status = 'CONFIRMED';
CREATE INDEX IF NOT EXISTS expiry_cleanup ON quotes (expires_at);

CREATE TABLE IF NOT EXISTS trip_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trip_id uuid NOT NULL REFERENCES trips(id),
    status text NOT NULL,
    changed_at bigint NOT NULL,
    actor_uid text
);

CREATE TABLE IF NOT EXISTS allocations (
    trip_id uuid REFERENCES trips(id),
    unit_id text NOT NULL,
    night date,
    rooms integer NOT NULL CHECK (rooms > 0),
    released_at bigint,
    PRIMARY KEY (trip_id, night),
    FOREIGN KEY (unit_id, night) REFERENCES inventory_nights(unit_id, night)
);

CREATE TABLE IF NOT EXISTS reviews (
    trip_id uuid PRIMARY KEY REFERENCES trips(id),
    stars integer NOT NULL CHECK (stars BETWEEN 1 AND 5),
    luggage_matched boolean NOT NULL,
    comment text NOT NULL CHECK (char_length(comment) <= 500),
    created_at bigint NOT NULL
);
