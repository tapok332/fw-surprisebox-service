CREATE EXTENSION IF NOT EXISTS "uuid-ossp";
CREATE EXTENSION IF NOT EXISTS "postgis";
CREATE EXTENSION IF NOT EXISTS "cube";
CREATE EXTENSION IF NOT EXISTS "earthdistance";

CREATE OR REPLACE FUNCTION update_timestamp()
    RETURNS TRIGGER AS
$$
BEGIN
    NEW.updated_at = NOW();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

-- Surprise Boxes
CREATE TABLE surprise_boxes (
    id                 UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    store_id           UUID NOT NULL,
    store_name         VARCHAR(255),
    store_lat          DOUBLE PRECISION,
    store_lng          DOUBLE PRECISION,
    title              VARCHAR(255) NOT NULL,
    description        TEXT,
    price_amount_minor BIGINT NOT NULL,
    price_currency     VARCHAR(3) NOT NULL,
    retail_price_amount_minor BIGINT,
    retail_price_currency     VARCHAR(3),
    image_url          VARCHAR(500),
    pickup_from        TIME,
    pickup_to          TIME,
    stock              INTEGER NOT NULL DEFAULT 0,
    delivery_available BOOLEAN NOT NULL DEFAULT FALSE,
    rating             DOUBLE PRECISION,
    recommended        BOOLEAN NOT NULL DEFAULT FALSE,
    category           VARCHAR(100),
    created_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at         TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Surprise Box Reservations
CREATE TABLE surprise_box_reservations (
    id         UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    box_id     UUID NOT NULL,
    profile_id UUID NOT NULL,
    status     VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_reservation_box FOREIGN KEY (box_id) REFERENCES surprise_boxes (id) ON DELETE CASCADE
);

-- Outbox events
CREATE TABLE outbox_events (
    id             UUID PRIMARY KEY DEFAULT uuid_generate_v4(),
    event_type     VARCHAR(100) NOT NULL,
    topic          VARCHAR(100) NOT NULL,
    event_key      VARCHAR(255),
    payload        TEXT NOT NULL,
    correlation_id UUID,
    published      BOOLEAN NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    published_at   TIMESTAMP WITH TIME ZONE
);

-- Processed events (idempotency)
CREATE TABLE processed_events (
    event_id     UUID PRIMARY KEY,
    event_type   VARCHAR(100) NOT NULL,
    processed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_surprise_boxes_store_id ON surprise_boxes (store_id);
CREATE INDEX idx_surprise_boxes_category ON surprise_boxes (category);
CREATE INDEX idx_surprise_boxes_recommended ON surprise_boxes (recommended) WHERE recommended = TRUE;
CREATE INDEX idx_surprise_boxes_stock ON surprise_boxes (stock) WHERE stock > 0;
CREATE INDEX idx_surprise_boxes_location ON surprise_boxes (store_lat, store_lng);
CREATE INDEX idx_reservations_box_id ON surprise_box_reservations (box_id);
CREATE INDEX idx_reservations_profile_id ON surprise_box_reservations (profile_id);
CREATE INDEX idx_reservations_status ON surprise_box_reservations (status);
CREATE INDEX idx_reservations_expires_at ON surprise_box_reservations (expires_at) WHERE status = 'ACTIVE';
CREATE INDEX idx_outbox_events_published ON outbox_events (published) WHERE published = FALSE;

-- Triggers
CREATE TRIGGER update_surprise_boxes_timestamp BEFORE UPDATE ON surprise_boxes FOR EACH ROW EXECUTE FUNCTION update_timestamp();
CREATE TRIGGER update_reservations_timestamp BEFORE UPDATE ON surprise_box_reservations FOR EACH ROW EXECUTE FUNCTION update_timestamp();
