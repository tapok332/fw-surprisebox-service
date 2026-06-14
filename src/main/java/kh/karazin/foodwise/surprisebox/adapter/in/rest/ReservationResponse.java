package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import java.time.Instant;
import java.util.UUID;

/**
 * Wire shape for reservation API responses.
 */
public record ReservationResponse(
        UUID reservationId,
        UUID boxId,
        UUID profileId,
        String status,
        Instant expiresAt
) {}
