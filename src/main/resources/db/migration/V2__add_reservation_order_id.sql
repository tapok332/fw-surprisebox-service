-- Reserve-then-order saga (ADR 0015): link an order-driven reservation to its order.
-- Nullable so existing rows and standalone (profile-scoped) reservations stay valid.
ALTER TABLE surprise_box_reservations
    ADD COLUMN order_id UUID;

-- Order-scoped compensation lookup (order.cancelled handler) hits ACTIVE/COMPLETED rows.
CREATE INDEX idx_reservations_order_id ON surprise_box_reservations (order_id) WHERE order_id IS NOT NULL;
