package kh.karazin.foodwise.surprisebox.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO for reservation API responses.
 */
public record ReservationResponse(
        UUID reservationId,
        UUID boxId,
        UUID profileId,
        String status,
        Instant expiresAt
) {}
