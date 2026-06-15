package kh.karazin.foodwise.surprisebox.adapter.in.rest;

import jakarta.validation.Valid;
import kh.karazin.foodwise.common.dto.internal.InternalReservationDto;
import kh.karazin.foodwise.common.dto.internal.InternalReserveBoxRequest;
import kh.karazin.foodwise.common.dto.internal.InternalSurpriseBoxDto;
import kh.karazin.foodwise.surprisebox.application.port.in.SurpriseBoxUseCase;
import kh.karazin.foodwise.surprisebox.domain.OrderId;
import kh.karazin.foodwise.surprisebox.domain.ProfileId;
import kh.karazin.foodwise.surprisebox.domain.Reservation;
import kh.karazin.foodwise.surprisebox.domain.SurpriseBoxId;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Internal API for inter-service communication (not exposed via gateway).
 *
 * <p>Returns typed internal DTOs per ADR 0010 — no {@code ApiResponse} envelope,
 * no public-DTO leak ({@code pickup}, {@code description}, {@code retailPrice},
 * {@code rating}, {@code category} are intentionally absent).
 */
@RestController
@RequestMapping("/internal/surprise-boxes")
@RequiredArgsConstructor
public class InternalSurpriseBoxController {

    private final SurpriseBoxUseCase surpriseBoxUseCase;

    @GetMapping("/{boxId}")
    public InternalSurpriseBoxDto getSurpriseBox(@PathVariable UUID boxId) {
        return SurpriseBoxRestMapper.toInternalDto(surpriseBoxUseCase.getById(new SurpriseBoxId(boxId)));
    }

    /**
     * Creates an order-linked reservation that holds stock for an order awaiting
     * payment (called by order-service at placement, ADR 0015). Oversell-safe: a
     * box with no stock fails with the use case's {@code RESOURCE_UNAVAILABLE}
     * (HTTP 409); an unknown box surfaces {@code ENTITY_NOT_FOUND} (HTTP 404).
     */
    @PostMapping("/{boxId}/reserve")
    public InternalReservationDto reserve(@PathVariable UUID boxId,
                                          @Valid @RequestBody InternalReserveBoxRequest request) {
        Reservation reservation = surpriseBoxUseCase.reserveForOrder(
                new SurpriseBoxId(boxId),
                new ProfileId(request.profileId()),
                new OrderId(request.orderId()));
        return SurpriseBoxRestMapper.toInternalReservationDto(reservation);
    }
}
